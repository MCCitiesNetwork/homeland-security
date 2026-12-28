package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.SentenceSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs sentence [player]} - shows an active jail sentence.
 * <p>
 * The target is optional: a prisoner checking their own time left is the everyday use, while
 * reading somebody else's sentence is police work and is gated on the detective or admin node.
 */
public final class SentenceCommand {

    private static final @NotNull String PLAYER = "player";

    private SentenceCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull JailHost plugin) {
        // Any-of gate: a detective or admin may read others' sentences even without the
        // self node, so the node this sender actually needs is decided in the handler.
        List<HomelandSecurityPermission> permissions = List.of(HomelandSecurityPermission.JAIL_SENTENCE_SELF,
                HomelandSecurityPermission.DETECTIVE, HomelandSecurityPermission.ADMIN_TOOLS);
        Command<CommandSourceStack> run = context -> execute(plugin, context);
        commands.hs().then(Commands.literal("sentence")
                .requires(CommandGates.anyOf(permissions))
                .executes(run)
                // A free string rather than a player argument: a sentence outlives the prisoner's
                // session, so PlayerTargetResolver must be free to resolve an offline account.
                // Prisoners are suggested only to a sender who may read somebody else's sentence.
                .then(Commands.argument(PLAYER, StringArgumentType.word())
                        .suggests(CommandPlayers.prisonerNamesFor(SentenceCommand::canViewOthers, plugin::jailingManager))
                        .executes(run)));
        commands.help("/hs sentence [player]", "Shows your own or another player's jail sentence", permissions);
    }

    private static int execute(@NotNull JailHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return Command.SINGLE_SUCCESS;
        }

        Optional<String> target = CommandArguments.optionalString(context, PLAYER);
        if (target.isEmpty()) {
            if (!(sender instanceof Player player)) {
                Messages.send(sender, MessageKeys.COMMON_CONSOLE_NEEDS_PLAYER,
                        Messages.value("usage", "/hs sentence <player>"));
                return Command.SINGLE_SUCCESS;
            }
            showSentence(plugin, sender, player.getUniqueId(), player.getName());
            return Command.SINGLE_SUCCESS;
        }

        // Others' sentences are for detectives and admins only.
        if (!canViewOthers(sender)) {
            Messages.send(sender, MessageKeys.SENTENCE_OTHERS_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }

        String typed = target.get();
        CommandPlayers.withTarget(plugin, sender, typed, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED,
                resolved -> showSentence(plugin, sender, resolved.uniqueIdentifier(), resolved.name()));
        return Command.SINGLE_SUCCESS;
    }

    private static boolean canViewOthers(@NotNull CommandSender sender) {
        return HomelandSecurityPermission.DETECTIVE.has(sender)
                || HomelandSecurityPermission.ADMIN_TOOLS.has(sender);
    }

    private static void showSentence(@NotNull JailHost plugin, @NotNull CommandSender sender, @NotNull UUID targetId, @NotNull String targetName) {
        JailingManager jailingManager = plugin.jailingManager();

        var activeSentence = jailingManager.getActiveSentence(targetId);
        long remainingMs = jailingManager.getRemainingSentenceMs(targetId).orElse(0L);

        ScreenText<JailSentenceMenuSettings> text = new ScreenText<>(
                plugin.jailMenuConfigProvider().jailSentenceMenuConfig(),
                activeSentence.map(row -> buildPlaceholders(targetName, remainingMs, row))
                        .orElseGet(() -> buildPlaceholders(targetName, remainingMs))
        );

        if (activeSentence.isEmpty() || remainingMs <= 0) {
            sender.sendMessage(Messages.of(MessageKeys.SENTENCE_NOT_SERVING, Messages.value("prisoner", targetName)));
            return;
        }

        JailSentenceMenu.SentenceState state = resolveState(
                Visibility.of(plugin.plugin().getServer()), sender, targetId,
                jailingManager.fugitiveManager()::isFugitive, Boolean.TRUE.equals(activeSentence.get().serving()));

        if (sender instanceof Player viewer) {
            JailSentenceMenu.open(plugin, text, state, viewer);
            return;
        }

        // Console: text summary instead of a dialog.
        var row = activeSentence.get();
        Messages.send(sender, MessageKeys.SENTENCE_HEADER, Messages.value("prisoner", targetName));
        Messages.send(sender, MessageKeys.SENTENCE_STATUS, Messages.markup("status", stateLabel(state)));
        Messages.send(sender, MessageKeys.SENTENCE_REMAINING, Messages.value("remaining", DurationUtil.format(remainingMs)));
        Messages.send(sender, MessageKeys.SENTENCE_JAIL,
                Messages.value("jail", row.jailRegionIdentifier().orElse("unknown")));
        Messages.send(sender, MessageKeys.SENTENCE_REASON,
                Messages.value("reason", row.reason().orElse("none recorded")));
    }

    // The state is an internal UI enum, so its wording lives in messages.yml rather than
    // DisplayValues, which sits in api and may not depend on the menu package.
    private static @NotNull Component stateLabel(@NotNull JailSentenceMenu.SentenceState state) {
        return Messages.of(switch (state) {
            case SERVING -> MessageKeys.SENTENCE_STATE_SERVING;
            case PAUSED -> MessageKeys.SENTENCE_STATE_PAUSED;
            case FUGITIVE -> MessageKeys.SENTENCE_STATE_FUGITIVE;
        });
    }

    /** A sentence runs, and an escape counts, only while its prisoner is online, so one hidden from the sender reads as paused. */
    static @NotNull JailSentenceMenu.SentenceState resolveState(
            @NotNull Visibility visibility,
            @NotNull CommandSender sender,
            @NotNull UUID targetId,
            @NotNull Predicate<Player> fugitive,
            boolean serving
    ) {
        Optional<Player> online = visibility.find(sender, targetId);
        if (online.isEmpty()) {
            return JailSentenceMenu.SentenceState.PAUSED;
        }
        if (fugitive.test(online.get())) {
            return JailSentenceMenu.SentenceState.FUGITIVE;
        }
        return serving
                ? JailSentenceMenu.SentenceState.SERVING
                : JailSentenceMenu.SentenceState.PAUSED;
    }

    /** A prisoner with no jail row on record still gets a screen, with the fallbacks below. */
    private static @NotNull Map<String, String> buildPlaceholders(@NotNull String targetName, long remainingMs) {
        return placeholders(targetName, remainingMs, 0L, "unknown", "N/A");
    }

    private static @NotNull Map<String, String> buildPlaceholders(
            @NotNull String targetName,
            long remainingMs,
            @NotNull SentenceSnapshot row
    ) {
        return placeholders(targetName, remainingMs,
                row.sentenceLengthMs().orElse(0L),
                row.jailRegionIdentifier().orElse("unknown"),
                row.reason().orElse("N/A"));
    }

    private static @NotNull Map<String, String> placeholders(
            @NotNull String targetName,
            long remainingMs,
            long totalMs,
            @NotNull String jailName,
            @NotNull String reason
    ) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", targetName);
        placeholders.put("%remaining_time%", DurationUtil.format(remainingMs));
        placeholders.put("%total_time%", DurationUtil.format(totalMs));
        placeholders.put("%jail_name%", jailName);
        placeholders.put("%reason%", reason);
        return placeholders;
    }
}
