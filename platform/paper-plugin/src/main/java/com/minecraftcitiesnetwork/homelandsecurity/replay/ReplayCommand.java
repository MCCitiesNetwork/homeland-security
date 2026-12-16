package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.Replay;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayState;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraController;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandSuggestions;
import com.minecraftcitiesnetwork.homelandsecurity.command.InvestigationArgument;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.ReplayCameraPermissions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * {@code /hs replay} - starts, joins and controls fight replays.
 * <p>
 * {@code /hs replay <case>} hands the case to the {@code ReplayManager}, which does all the
 * join-flow talking - preparing, started, joined and every refusal - so this command never says
 * anything about that outcome. The control forms ({@code stop}, {@code pause}, {@code resume},
 * {@code reverse}, {@code speed}, {@code pauses}) act on the replay the sender is inside, and the
 * camera forms ({@code freecam}, {@code lockcam}, {@code spectate}) on the camera seat inside it;
 * Brigadier matches those literals before the case argument, so {@code stop} can never parse as a case
 * reference. A bare {@code /hs replay} opens the settings menu for whoever is already watching,
 * pausing the replay and telling the other viewers who took the controls.
 * <p>
 * Every handler re-checks that the manager exists: it is built in {@code lateInit}, after the
 * commands register, and readiness can flip between argument parsing and the handler running -
 * the same reasoning as {@code SearchCommand.notReady}.
 */
public final class ReplayCommand {

    private static final @NotNull String CASE = "case";
    private static final @NotNull String MULTIPLIER = "multiplier";
    private static final @NotNull String ACTOR = "actor";

    private ReplayCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull ReplayHost plugin) {
        commands.hs().then(tree(plugin));
        help(commands);
    }

    private static @NotNull LiteralArgumentBuilder<CommandSourceStack> tree(@NotNull ReplayHost plugin) {
        // Only the cases the sender may watch: offered, and accepted. The manager refuses the rest
        // as well, since a reference can be typed for a case this never offered.
        InvestigationArgument cases = InvestigationArgument.replayable(plugin);
        Command<CommandSourceStack> spectate = context -> spectate(plugin, context);

        return Commands.literal("replay")
                .requires(CommandGates.anyOf(ReplaySettingsMenu.PERMISSION))
                .executes(context -> settings(plugin, context))
                .then(Commands.literal("stop").executes(context -> stop(plugin, context)))
                .then(Commands.literal("pause").executes(context -> pause(plugin, context)))
                .then(Commands.literal("resume").executes(context -> resume(plugin, context)))
                .then(Commands.literal("reverse").executes(context -> reverse(plugin, context)))
                .then(Commands.literal("speed")
                        .then(Commands.argument(MULTIPLIER, DoubleArgumentType.doubleArg(0.01, 100.0))
                                .executes(context -> speed(plugin, context))))
                .then(Commands.literal("reload").executes(context -> reload(plugin, context)))
                // 'pauses' names the fight's pauses, not the replay's: 'on' plays them in real
                // time, 'off' skips the dead time - so 'off' maps to setSkippingPauses(true).
                .then(Commands.literal("pauses")
                        .then(Commands.literal("on").executes(context -> setPauses(plugin, context, false)))
                        .then(Commands.literal("off").executes(context -> setPauses(plugin, context, true))))
                // The camera forms carry their own node on top of the base replay one; the
                // base requirement on the replay word applies to them as well.
                .then(Commands.literal("freecam")
                        .requires(holding(ReplayCameraPermissions.FREECAM))
                        .executes(context -> freecam(plugin, context)))
                .then(Commands.literal("lockcam")
                        .requires(holding(ReplayCameraPermissions.FREECAM))
                        .executes(context -> lockcam(plugin, context)))
                // Greedy, because the suggested names are display names and a nickname may carry
                // spaces. Without the argument the command steps out of the current spectate.
                .then(Commands.literal("spectate")
                        .requires(holding(ReplayCameraPermissions.SPECTATE))
                        .executes(spectate)
                        .then(Commands.argument(ACTOR, StringArgumentType.greedyString())
                                .suggests(actorSuggestions(plugin))
                                .executes(spectate)))
                .then(cases.node(CASE)
                        .suggests(caseSuggestionsUnlessViewing(plugin, cases))
                        .executes(context -> startOrJoin(plugin, cases, context)));
    }

    /** Every replay command needs a player: each acts on the replay the sender is watching, or joins one. */
    private static void help(@NotNull CommandRegistration commands) {
        HomelandSecurityPermission replay = ReplaySettingsMenu.PERMISSION;
        commands.help("/hs replay", "Opens the replay settings menu; pauses the replay while you adjust it", replay).playersOnly();
        commands.help("/hs replay stop", "Leaves the replay you are watching", replay).playersOnly();
        commands.help("/hs replay pause", "Pauses the replay you are watching", replay).playersOnly();
        commands.help("/hs replay resume", "Resumes a paused replay", replay).playersOnly();
        commands.help("/hs replay reverse", "Flips the replay's playback direction", replay).playersOnly();
        commands.help("/hs replay speed <multiplier>", "Sets the replay's playback speed", replay).playersOnly();
        commands.help("/hs replay reload", "Rebuilds your view of the replay - every actor and label re-sent", replay).playersOnly();
        commands.help("/hs replay pauses on", "Plays the fight's idle stretches in real time; restarts the replay", replay).playersOnly();
        commands.help("/hs replay pauses off", "Skips the fight's idle stretches; restarts the replay", replay).playersOnly();
        cameraHelp(commands, "/hs replay freecam", "Releases your replay camera from its ride, to fly yourself",
                ReplayCameraPermissions.FREECAM);
        cameraHelp(commands, "/hs replay lockcam", "Snaps your replay camera back onto its ride, wherever the ride is now",
                ReplayCameraPermissions.FREECAM);
        cameraHelp(commands, "/hs replay spectate [actor]",
                "Watches the replay through a participant's eyes; no name returns to the ride",
                ReplayCameraPermissions.SPECTATE);
        commands.help("/hs replay <case>", "Starts or joins the replay of a case", replay).playersOnly();
    }

    /** A sender holding {@code cameraNode}, a camera permission that is not one of the plugin's own. */
    private static @NotNull Predicate<CommandSourceStack> holding(@NotNull String cameraNode) {
        return source -> source.getSender().hasPermission(cameraNode);
    }

    /** A camera command's help line: it needs the replay permission and {@code cameraNode} as well. */
    private static void cameraHelp(
            @NotNull CommandRegistration commands, @NotNull String usage, @NotNull String description, @NotNull String cameraNode) {
        HomelandSecurityPermission replay = ReplaySettingsMenu.PERMISSION;
        commands.help(usage, description, sender -> replay.has(sender) && sender.hasPermission(cameraNode),
                replay.permission() + " & " + cameraNode).playersOnly();
    }

    /**
     * A bare {@code /hs replay} - the settings menu for the replay the sender is watching.
     * <p>
     * Opening pauses the replay through the same {@code pause()} call the pause form makes - the
     * scene freezing under every viewer at once - so before the dialog goes up, every
     * <em>other</em> viewer is told by name who is holding the controls. A frozen scene that
     * announces itself reads as somebody's doing; one that does not reads as a bug.
     */
    private static int settings(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            Messages.send(CommandArguments.sender(context), MessageKeys.COMMON_CONSOLE_NEEDS_PLAYER,
                    Messages.value("usage", "/hs replay <case>"));
            return Command.SINGLE_SUCCESS;
        }
        Optional<Replay> viewed = viewedReplay(plugin, player);
        if (viewed.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        Replay replay = viewed.orElseThrow();
        replay.pause();

        String editorName = PlayerNames.displayName(player.getUniqueId());
        replay.viewers().stream()
                .filter(viewerId -> !viewerId.equals(player.getUniqueId()))
                .map(plugin.plugin().getServer()::getPlayer)
                .filter(Objects::nonNull)
                .forEach(other -> Messages.send(other, MessageKeys.REPLAY_SETTINGS_ADJUSTING, Messages.value("name", editorName)));

        ReplaySettingsMenu.open(plugin, player);
        return Command.SINGLE_SUCCESS;
    }

    /** {@code /hs replay <case>} - the manager reports every outcome itself, so nothing here does. */
    private static int startOrJoin(
            @NotNull ReplayHost plugin,
            @NotNull InvestigationArgument cases,
            @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        if (!plugin.isInvestigationManagerReady() || !plugin.isReplayManagerReady()) {
            Messages.send(player, MessageKeys.INVESTIGATION_LOADING);
            return Command.SINGLE_SUCCESS;
        }
        Optional<Investigation<?, ?>> investigation = cases.resolveOrTell(context, CASE);
        if (investigation.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        plugin.replayManager().startOrJoin(investigation.get(), player);
        return Command.SINGLE_SUCCESS;
    }

    /** {@code /hs replay stop} - {@code leave} restores the player and sends its own left-message. */
    private static int stop(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        if (!plugin.isReplayManagerReady() || !plugin.replayManager().isViewing(player.getUniqueId())) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        plugin.replayManager().leave(player);
        return Command.SINGLE_SUCCESS;
    }

    /** {@code /hs replay reload} - rebuilds the caller's view of the scene from nothing. */
    private static int reload(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        if (viewedReplay(plugin, player).isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        plugin.replayManager().refreshViewer(player);
        Messages.send(player, MessageKeys.REPLAY_RELOADED);
        return Command.SINGLE_SUCCESS;
    }

    private static int pause(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        Optional<Replay> viewed = viewedReplay(plugin, player);
        if (viewed.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        Replay replay = viewed.orElseThrow();
        replay.pause();
        Messages.send(player, MessageKeys.REPLAY_PAUSED);
        return Command.SINGLE_SUCCESS;
    }

    private static int resume(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        Optional<Replay> viewed = viewedReplay(plugin, player);
        if (viewed.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        Replay replay = viewed.orElseThrow();
        // A frozen-at-the-end replay does not resume - only reverse or stop leave that state -
        // and claiming it resumed would leave the player staring at a still scene, confused.
        if (replay.state() == ReplayState.FINISHED) {
            Messages.send(player, MessageKeys.REPLAY_FINISHED);
            return Command.SINGLE_SUCCESS;
        }
        replay.play();
        Messages.send(player, MessageKeys.REPLAY_RESUMED);
        return Command.SINGLE_SUCCESS;
    }

    private static int reverse(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        Optional<Replay> viewed = viewedReplay(plugin, player);
        if (viewed.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        Replay replay = viewed.orElseThrow();
        replay.reverse();
        Messages.send(player, MessageKeys.REPLAY_REVERSED);
        return Command.SINGLE_SUCCESS;
    }

    private static int speed(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        Optional<Replay> viewed = viewedReplay(plugin, player);
        if (viewed.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        Replay replay = viewed.orElseThrow();
        double requested = CommandArguments.doubleValue(context, MULTIPLIER);
        replay.setSpeedMultiplier(requested);
        // The replay clamps to its configured bounds, so the confirmation reads the value back
        // rather than echoing what was typed.
        Messages.send(player, MessageKeys.REPLAY_SPEED_SET,
                Messages.value("multiplier", ReplaySettingsMenu.formatMultiplier(replay.speedMultiplier())));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * {@code /hs replay pauses on|off} - both literals land here with the skip flag they mean.
     * The replay itself ignores an unchanged value, so repeating the command never rewinds; the
     * confirmation repeats either way, which costs nothing and always states the current mode.
     */
    private static int setPauses(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context, boolean skipPauses) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        Optional<Replay> viewed = viewedReplay(plugin, player);
        if (viewed.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Command.SINGLE_SUCCESS;
        }
        Replay replay = viewed.orElseThrow();
        replay.setSkippingPauses(skipPauses);
        Messages.send(player, skipPauses ? MessageKeys.REPLAY_PAUSES_OFF : MessageKeys.REPLAY_PAUSES_ON);
        return Command.SINGLE_SUCCESS;
    }

    /** {@code /hs replay freecam} - lifts the seat's movement lock and hands over the flying. */
    private static int freecam(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<SeatedViewer> seatedViewer = seatedViewer(plugin, context);
        if (seatedViewer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        SeatedViewer seated = seatedViewer.orElseThrow();
        seated.controller().freecam(seated.player());
        Messages.send(seated.player(), MessageKeys.REPLAY_CAMERA_FREECAM);
        return Command.SINGLE_SUCCESS;
    }

    /** {@code /hs replay lockcam} - back onto the ride, at the pose the ride is at right now. */
    private static int lockcam(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<SeatedViewer> seatedViewer = seatedViewer(plugin, context);
        if (seatedViewer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        SeatedViewer seated = seatedViewer.orElseThrow();
        seated.controller().lockToPath(seated.player());
        Messages.send(seated.player(), MessageKeys.REPLAY_CAMERA_LOCKED);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * {@code /hs replay spectate [participant]} - through an actor's eyes, resolved by the same
     * display name the marker over their head shows. Without a name it steps back onto the ride,
     * so a spectating viewer always has a way out that does not need the exact name again.
     */
    private static int spectate(@NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<SeatedViewer> seatedViewer = seatedViewer(plugin, context);
        if (seatedViewer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        SeatedViewer seated = seatedViewer.orElseThrow();
        Player player = seated.player();

        Optional<String> actorName = CommandArguments.optionalString(context, ACTOR);
        if (actorName.isEmpty()) {
            seated.controller().stopSpectating(player);
            Messages.send(player, MessageKeys.REPLAY_CAMERA_LOCKED);
            return Command.SINGLE_SUCCESS;
        }

        Optional<ReplayActor> found = findActorByDisplayName(seated.replay(), actorName.orElseThrow());
        if (found.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_UNKNOWN_ACTOR,
                    Messages.value("name", actorName.orElseThrow()));
            return Command.SINGLE_SUCCESS;
        }
        ReplayActor actor = found.orElseThrow();
        // Refused with the reason rather than silently ignored: the actor exists, but a body the
        // playhead has despawned - a victim past the death moment, an entrance still ahead - is
        // nothing a client camera can ride. The controller re-checks on the actual spectate too.
        if (!seated.replay().cameraRig().isActorWatchable(actor.actorUniqueIdentifier())) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_ACTOR_OFF_STAGE,
                    Messages.value("name", actor.displayNameText()));
            return Command.SINGLE_SUCCESS;
        }
        seated.controller().spectate(player, actor.actorUniqueIdentifier());
        Messages.send(player, MessageKeys.REPLAY_CAMERA_SPECTATING,
                Messages.value("name", actor.displayNameText()));
        return Command.SINGLE_SUCCESS;
    }

    /** A seated sender's player, replay and controller. */
    private record SeatedViewer(
            @NotNull Player player,
            @NotNull InvestigationReplayImp<?> replay,
            @NotNull CameraController controller
    ) {}

    /**
     * Resolves the sender into a camera seat, sending the honest refusal at whichever step fails:
     * not in a replay at all, or in one whose camera never seated them - no ride was planned, or
     * they lack the base camera permission the automatic seat checks.
     */
    private static @NotNull Optional<SeatedViewer> seatedViewer(
            @NotNull ReplayHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        if (!(CommandArguments.sender(context) instanceof Player player)) {
            return Optional.empty();
        }
        Optional<InvestigationReplayImp<?>> viewed = viewedInvestigationReplay(plugin, player);
        if (viewed.isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return Optional.empty();
        }
        InvestigationReplayImp<?> replayImp = viewed.orElseThrow();
        Optional<CameraController> controller = replayImp.cameraRig().controller();
        if (controller.isEmpty() || controller.orElseThrow().getCamera(player.getUniqueId()).isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_NOT_SEATED);
            return Optional.empty();
        }
        return Optional.of(new SeatedViewer(player, replayImp, controller.orElseThrow()));
    }

    /**
     * The actor whose display name matches, case-insensitively - the same text the marker over the
     * actor's head shows, which is what the suggestions offered. First match wins on a collision;
     * two participants sharing a display name cannot be told apart by name however this resolves.
     */
    private static @NotNull Optional<ReplayActor> findActorByDisplayName(
            @NotNull InvestigationReplayImp<?> replay,
            @NotNull String displayName
    ) {
        String wanted = displayName.trim();
        return replay.actors().stream().filter(actor -> actor.displayNameText().equalsIgnoreCase(wanted)).findFirst();
    }

    /** The current replay's cast, by display name - empty for anyone not inside a replay. */
    private static @NotNull SuggestionProvider<CommandSourceStack> actorSuggestions(@NotNull ReplayHost plugin) {
        return CommandSuggestions.of((sender, typed) -> {
            if (!(sender instanceof Player player)) {
                return List.of();
            }
            Optional<InvestigationReplayImp<?>> viewed = viewedInvestigationReplay(plugin, player);
            if (viewed.isEmpty()) {
                return List.of();
            }
            return viewed.orElseThrow().actors().stream()
                    .map(ReplayActor::displayNameText)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed))
                    .toList();
        });
    }

    /**
     * The replay the player is inside, or empty - covering both a manager that is not built yet and
     * a player who is not viewing anything. The two cases earn the same answer because the player
     * can do the same amount about either.
     */
    private static @NotNull Optional<Replay> viewedReplay(@NotNull ReplayHost plugin, @NotNull Player player) {
        if (!plugin.isReplayManagerReady()) {
            return Optional.empty();
        }
        return plugin.replayManager().getReplayByViewer(player.getUniqueId());
    }

    /** The replay the player is inside when it is an investigation's, which is the only kind there is. */
    private static @NotNull Optional<InvestigationReplayImp<?>> viewedInvestigationReplay(
            @NotNull ReplayHost plugin, @NotNull Player player) {
        return viewedReplay(plugin, player).flatMap(replay -> replay instanceof InvestigationReplayImp<?> imp
                ? Optional.<InvestigationReplayImp<?>>of(imp)
                : Optional.empty());
    }

    /**
     * The case argument's own suggestions, muted while the sender is already inside a replay: the
     * honest next step then is {@code stop}, not another case, and offering references would
     * complete a join the manager is going to refuse.
     */
    private static @NotNull SuggestionProvider<CommandSourceStack> caseSuggestionsUnlessViewing(
            @NotNull ReplayHost plugin, @NotNull InvestigationArgument cases) {
        SuggestionProvider<CommandSourceStack> delegate = cases.suggestions();
        return (context, builder) -> {
            if (context.getSource().getSender() instanceof Player player
                    && plugin.isReplayManagerReady()
                    && plugin.replayManager().isViewing(player.getUniqueId())) {
                return builder.buildFuture();
            }
            return delegate.getSuggestions(context, builder);
        };
    }
}
