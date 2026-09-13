package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.replay.Replay;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayState;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.ReplayActor;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraController;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.parser.InvestigationParser;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.replay.ReplaySettingsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.InvestigationReplayImp;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.ReplayCameraPermissions;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.ParserDescriptor;
import org.incendo.cloud.parser.standard.DoubleParser;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /hs replay} - starts, joins and controls fight replays.
 * <p>
 * {@code /hs replay <case>} hands the case to the {@code ReplayManager}, which does all the
 * join-flow talking - preparing, started, joined and every refusal - so this bean never says
 * anything about that outcome. The control forms ({@code stop}, {@code pause}, {@code resume},
 * {@code reverse}, {@code speed}, {@code pauses}) act on the replay the sender is inside, and the
 * camera forms ({@code freecam}, {@code lockcam}, {@code spectate}) on the camera seat inside it;
 * Cloud matches those literals before the case argument, so {@code stop} can never parse as a case
 * reference. A bare {@code /hs replay} opens the settings menu for whoever is already watching,
 * pausing the replay and telling the other viewers who took the controls.
 * <p>
 * Every handler re-checks that the manager exists: it is built in {@code lateInit}, after the
 * commands register, and readiness can flip between argument parsing and the handler running -
 * the same reasoning as {@code SearchCommand.notReady}.
 */
public record ReplayCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String INVESTIGATION = "investigation";
    private static final String MULTIPLIER = "multiplier";
    private static final String ACTOR = "actor";

    public ReplayCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> replay = builder
                .literal("replay")
                .permission(HomelandSecurityPermission.REPLAY.getPermission());

        // Only the cases the sender may watch: offered, and accepted. The manager refuses the rest
        // as well, since a reference can be typed for a case this never offered.
        ParserDescriptor<Source, Investigation<?, ?>> caseParser = InvestigationParser.replayableInvestigationParser(plugin);

        return List.of(
                replay.commandDescription(Description.of("Opens the replay settings menu; pauses the replay while you adjust it"))
                        .handler(this::settings)
                        .build(),

                replay.literal("stop")
                        .commandDescription(Description.of("Leaves the replay you are watching"))
                        .handler(this::stop)
                        .build(),

                replay.literal("pause")
                        .commandDescription(Description.of("Pauses the replay you are watching"))
                        .handler(this::pause)
                        .build(),

                replay.literal("resume")
                        .commandDescription(Description.of("Resumes a paused replay"))
                        .handler(this::resume)
                        .build(),

                replay.literal("reverse")
                        .commandDescription(Description.of("Flips the replay's playback direction"))
                        .handler(this::reverse)
                        .build(),

                replay.literal("speed")
                        .required(MULTIPLIER, DoubleParser.doubleParser(0.01, 100.0))
                        .commandDescription(Description.of("Sets the replay's playback speed"))
                        .handler(this::speed)
                        .build(),

                replay.literal("reload")
                        .commandDescription(Description.of("Rebuilds your view of the replay - every actor and label re-sent"))
                        .handler(this::reload)
                        .build(),

                // 'pauses' names the fight's pauses, not the replay's: 'on' plays them in real
                // time, 'off' skips the dead time - so 'off' maps to setSkippingPauses(true).
                replay.literal("pauses").literal("on")
                        .commandDescription(Description.of("Plays the fight's idle stretches in real time; restarts the replay"))
                        .handler(context -> setPauses(context, false))
                        .build(),

                replay.literal("pauses").literal("off")
                        .commandDescription(Description.of("Skips the fight's idle stretches; restarts the replay"))
                        .handler(context -> setPauses(context, true))
                        .build(),

                // The camera forms carry their own node on top of the base replay one - .permission
                // on a derived builder replaces the inherited node, so both are stated explicitly.
                replay.literal("freecam")
                        .permission(Permission.allOf(
                                Permission.permission(HomelandSecurityPermission.REPLAY.getPermission()),
                                Permission.permission(ReplayCameraPermissions.FREECAM)))
                        .commandDescription(Description.of("Releases your replay camera from its ride, to fly yourself"))
                        .handler(this::freecam)
                        .build(),

                replay.literal("lockcam")
                        .permission(Permission.allOf(
                                Permission.permission(HomelandSecurityPermission.REPLAY.getPermission()),
                                Permission.permission(ReplayCameraPermissions.FREECAM)))
                        .commandDescription(Description.of("Snaps your replay camera back onto its ride, wherever the ride is now"))
                        .handler(this::lockcam)
                        .build(),

                // Greedy, because the suggested names are display names and a nickname may carry
                // spaces. Without the argument the command steps out of the current spectate.
                replay.literal("spectate")
                        .permission(Permission.allOf(
                                Permission.permission(HomelandSecurityPermission.REPLAY.getPermission()),
                                Permission.permission(ReplayCameraPermissions.SPECTATE)))
                        .optional(ACTOR, StringParser.greedyStringParser(), actorSuggestions())
                        .commandDescription(Description.of("Watches the replay through a participant's eyes; no name returns to the ride"))
                        .handler(this::spectate)
                        .build(),

                replay.required(INVESTIGATION, caseParser, caseSuggestionsUnlessViewing(caseParser))
                        .commandDescription(Description.of("Starts or joins the replay of a case"))
                        .handler(this::startOrJoin)
                        .build()
        );
    }

    /**
     * A bare {@code /hs replay} - the settings menu for the replay the sender is watching.
     * <p>
     * Opening pauses the replay through the same {@code pause()} call the pause form makes - the
     * scene freezing under every viewer at once - so before the dialog goes up, every
     * <em>other</em> viewer is told by name who is holding the controls. A frozen scene that
     * announces itself reads as somebody's doing; one that does not reads as a bug.
     */
    private void settings(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            Messages.send(context.sender().source(), MessageKeys.COMMON_CONSOLE_NEEDS_PLAYER,
                    Messages.value("usage", "/hs replay <case>"));
            return;
        }
        Replay replay = viewedReplay(player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        replay.pause();

        String editorName = PlayerNames.displayName(player.getUniqueId());
        for (UUID viewerId : replay.getViewers()) {
            if (viewerId.equals(player.getUniqueId())) {
                continue;
            }
            Player other = plugin.getServer().getPlayer(viewerId);
            if (other != null) {
                Messages.send(other, MessageKeys.REPLAY_SETTINGS_ADJUSTING,
                        Messages.value("name", editorName));
            }
        }

        ReplaySettingsMenu.open(plugin, player);
    }

    /** {@code /hs replay <case>} - the manager reports every outcome itself, so nothing here does. */
    private void startOrJoin(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        if (!plugin.isInvestigationManagerReady() || !plugin.isReplayManagerReady()) {
            Messages.send(player, MessageKeys.INVESTIGATION_LOADING);
            return;
        }
        Investigation<?, ?> investigation = context.get(INVESTIGATION);
        plugin.getReplayManager().startOrJoin(investigation, player);
    }

    /** {@code /hs replay stop} - {@code leave} restores the player and sends its own left-message. */
    private void stop(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        if (!plugin.isReplayManagerReady() || !plugin.getReplayManager().isViewing(player.getUniqueId())) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        plugin.getReplayManager().leave(player);
    }

    /** {@code /hs replay reload} - rebuilds the caller's view of the scene from nothing. */
    private void reload(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        if (viewedReplay(player) == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        plugin.getReplayManager().refreshViewer(player);
        Messages.send(player, MessageKeys.REPLAY_RELOADED);
    }

    private void pause(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        Replay replay = viewedReplay(player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        replay.pause();
        Messages.send(player, MessageKeys.REPLAY_PAUSED);
    }

    private void resume(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        Replay replay = viewedReplay(player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        // A frozen-at-the-end replay does not resume - only reverse or stop leave that state -
        // and claiming it resumed would leave the player staring at a still scene, confused.
        if (replay.getState() == ReplayState.FINISHED) {
            Messages.send(player, MessageKeys.REPLAY_FINISHED);
            return;
        }
        replay.play();
        Messages.send(player, MessageKeys.REPLAY_RESUMED);
    }

    private void reverse(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        Replay replay = viewedReplay(player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        replay.reverse();
        Messages.send(player, MessageKeys.REPLAY_REVERSED);
    }

    private void speed(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        Replay replay = viewedReplay(player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        double requested = context.get(MULTIPLIER);
        replay.setSpeedMultiplier(requested);
        // The replay clamps to its configured bounds, so the confirmation reads the value back
        // rather than echoing what was typed.
        Messages.send(player, MessageKeys.REPLAY_SPEED_SET,
                Messages.value("multiplier", formatMultiplier(replay.getSpeedMultiplier())));
    }

    /**
     * {@code /hs replay pauses on|off} - both literals land here with the skip flag they mean.
     * The replay itself ignores an unchanged value, so repeating the command never rewinds; the
     * confirmation repeats either way, which costs nothing and always states the current mode.
     */
    private void setPauses(@NotNull CommandContext<Source> context, boolean skipPauses) {
        if (!(context.sender().source() instanceof Player player)) {
            return;
        }
        Replay replay = viewedReplay(player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        replay.setSkippingPauses(skipPauses);
        Messages.send(player, skipPauses ? MessageKeys.REPLAY_PAUSES_OFF : MessageKeys.REPLAY_PAUSES_ON);
    }

    /** {@code /hs replay freecam} - lifts the seat's movement lock and hands over the flying. */
    private void freecam(@NotNull CommandContext<Source> context) {
        SeatedViewer seated = seatedViewer(context);
        if (seated == null) {
            return;
        }
        seated.controller().freecam(seated.player());
        Messages.send(seated.player(), MessageKeys.REPLAY_CAMERA_FREECAM);
    }

    /** {@code /hs replay lockcam} - back onto the ride, at the pose the ride is at right now. */
    private void lockcam(@NotNull CommandContext<Source> context) {
        SeatedViewer seated = seatedViewer(context);
        if (seated == null) {
            return;
        }
        seated.controller().lockToPath(seated.player());
        Messages.send(seated.player(), MessageKeys.REPLAY_CAMERA_LOCKED);
    }

    /**
     * {@code /hs replay spectate [participant]} - through an actor's eyes, resolved by the same
     * display name the marker over their head shows. Without a name it steps back onto the ride,
     * so a spectating viewer always has a way out that does not need the exact name again.
     */
    private void spectate(@NotNull CommandContext<Source> context) {
        SeatedViewer seated = seatedViewer(context);
        if (seated == null) {
            return;
        }
        Player player = seated.player();

        Optional<String> actorName = context.optional(ACTOR);
        if (actorName.isEmpty()) {
            seated.controller().spectate(player, null);
            Messages.send(player, MessageKeys.REPLAY_CAMERA_LOCKED);
            return;
        }

        ReplayActor actor = findActorByDisplayName(seated.replay(), actorName.get());
        if (actor == null) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_UNKNOWN_ACTOR,
                    Messages.value("name", actorName.get()));
            return;
        }
        // Refused with the reason rather than silently ignored: the actor exists, but a body the
        // playhead has despawned - a victim past the death moment, an entrance still ahead - is
        // nothing a client camera can ride. The controller re-checks on the actual spectate too.
        if (!seated.replay().getCameraRig().isActorWatchable(actor.getActorUniqueIdentifier())) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_ACTOR_OFF_STAGE,
                    Messages.value("name", actor.getDisplayNameText()));
            return;
        }
        seated.controller().spectate(player, actor.getActorUniqueIdentifier());
        Messages.send(player, MessageKeys.REPLAY_CAMERA_SPECTATING,
                Messages.value("name", actor.getDisplayNameText()));
    }

    /** A seated sender's player, replay and controller - or null, with the refusal already sent. */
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
    private @Nullable SeatedViewer seatedViewer(@NotNull CommandContext<Source> context) {
        if (!(context.sender().source() instanceof Player player)) {
            return null;
        }
        if (!(viewedReplay(player) instanceof InvestigationReplayImp<?> replayImp)) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return null;
        }
        CameraController controller = replayImp.getCameraRig().getController();
        if (controller == null || controller.getCamera(player.getUniqueId()).isEmpty()) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_NOT_SEATED);
            return null;
        }
        return new SeatedViewer(player, replayImp, controller);
    }

    /**
     * The actor whose display name matches, case-insensitively - the same text the marker over the
     * actor's head shows, which is what the suggestions offered. First match wins on a collision;
     * two participants sharing a display name cannot be told apart by name however this resolves.
     */
    private static @Nullable ReplayActor findActorByDisplayName(
            @NotNull InvestigationReplayImp<?> replay,
            @NotNull String displayName
    ) {
        for (ReplayActor actor : replay.getActors()) {
            if (actor.getDisplayNameText().equalsIgnoreCase(displayName.trim())) {
                return actor;
            }
        }
        return null;
    }

    /** The current replay's cast, by display name - empty for anyone not inside a replay. */
    private @NotNull SuggestionProvider<Source> actorSuggestions() {
        return SuggestionProvider.blocking((context, _) -> {
            if (!(context.sender().source() instanceof Player player)
                    || !(viewedReplay(player) instanceof InvestigationReplayImp<?> replayImp)) {
                return List.of();
            }
            List<Suggestion> names = new ArrayList<>();
            for (ReplayActor actor : replayImp.getActors()) {
                names.add(Suggestion.suggestion(actor.getDisplayNameText()));
            }
            return names;
        });
    }

    /**
     * The replay the player is inside, or null - covering both a manager that is not built yet and
     * a player who is not viewing anything. The two cases earn the same answer because the player
     * can do the same amount about either.
     */
    private @Nullable Replay viewedReplay(@NotNull Player player) {
        if (!plugin.isReplayManagerReady()) {
            return null;
        }
        return plugin.getReplayManager().getReplayByViewer(player.getUniqueId());
    }

    /** {@code 2.0} reads as {@code 2} and {@code 1.50} as {@code 1.5}; never scientific notation. */
    private static @NotNull String formatMultiplier(double multiplier) {
        return BigDecimal.valueOf(multiplier).stripTrailingZeros().toPlainString();
    }

    /**
     * The case argument's own suggestions, muted while the sender is already inside a replay: the
     * honest next step then is {@code stop}, not another case, and offering references would
     * complete a join the manager is going to refuse.
     */
    private @NotNull SuggestionProvider<Source> caseSuggestionsUnlessViewing(
            @NotNull ParserDescriptor<Source, Investigation<?, ?>> caseParser) {
        SuggestionProvider<Source> delegate = caseParser.parser().suggestionProvider();
        return (context, input) -> {
            CommandSender sender = context.sender().source();
            if (sender instanceof Player player
                    && plugin.isReplayManagerReady()
                    && plugin.getReplayManager().isViewing(player.getUniqueId())) {
                return CompletableFuture.completedFuture(List.<Suggestion>of());
            }
            return delegate.suggestionsFuture(context, input);
        };
    }
}
