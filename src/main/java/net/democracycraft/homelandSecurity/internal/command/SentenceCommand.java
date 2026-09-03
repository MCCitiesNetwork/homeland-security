package net.democracycraft.homelandSecurity.internal.command;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailSentenceMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailSentenceMenu;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDao;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.context.CommandInput;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.permission.Permission;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * {@code /hs sentence [player]} - shows an active jail sentence.
 * <p>
 * The target is optional: a prisoner checking their own time left is the everyday use, while
 * reading somebody else's sentence is police work and is gated on the detective or admin node.
 */
public record SentenceCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    public SentenceCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("sentence")
                .commandDescription(Description.of("Shows your own or another player's jail sentence"))
                // Any-of gate: a detective or admin may read others' sentences even without the
                // self node, so the node this sender actually needs is decided in the handler.
                .permission(Permission.anyOf(
                        Permission.permission(HomelandSecurityPermission.JAIL_SENTENCE_SELF.getPermission()),
                        Permission.permission(HomelandSecurityPermission.DETECTIVE.getPermission()),
                        Permission.permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())))
                // A free string rather than a player parser: a sentence outlives the prisoner's
                // session, so PlayerTargetResolver must be free to resolve an offline account.
                .optional("player", StringParser.stringParser(), SuggestionProvider.blocking(this::suggestPrisoners))
                .handler(this::execute)
                .build();
    }

    private @NotNull Iterable<@NotNull Suggestion> suggestPrisoners(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        if (!canViewOthers(context.sender().source())) {
            return List.of();
        }

        JailingManager jailingManager;
        try {
            jailingManager = plugin.getJailingManager();
        } catch (IllegalStateException notReady) {
            return List.of(); // completing before lateInit finished must not throw
        }

        String partial = input.peekString().toLowerCase();
        List<Suggestion> suggestions = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (jailingManager.isJailed(online.getUniqueId())
                    && online.getName().toLowerCase().startsWith(partial)) {
                suggestions.add(Suggestion.suggestion(online.getName()));
            }
        }
        return suggestions;
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return;
        }

        Optional<String> target = context.optional("player");
        if (target.isEmpty()) {
            if (!(sender instanceof Player player)) {
                Messages.send(sender, MessageKeys.COMMON_CONSOLE_NEEDS_PLAYER,
                        Messages.value("usage", "/hs sentence <player>"));
                return;
            }
            showSentence(sender, player.getUniqueId(), player.getName());
            return;
        }

        // Others' sentences are for detectives and admins only.
        if (!canViewOthers(sender)) {
            Messages.send(sender, MessageKeys.SENTENCE_OTHERS_NO_PERMISSION);
            return;
        }

        String typed = target.get();
        PlayerTargetResolver.resolve(plugin, typed)
                .thenAccept(resolved -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (resolved == null) {
                        Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", typed));
                        return;
                    }
                    showSentence(sender, resolved.uniqueIdentifier(), resolved.name());
                }))
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED,
                                    Messages.value("error", ex.getMessage())));
                    return null;
                });
    }

    private boolean canViewOthers(@NotNull CommandSender sender) {
        return HomelandSecurityPermission.DETECTIVE.has(sender)
                || HomelandSecurityPermission.ADMIN_TOOLS.has(sender);
    }

    private void showSentence(@NotNull CommandSender sender, @NotNull UUID targetId, @NotNull String targetName) {
        JailingManager jailingManager = plugin.getJailingManager();

        var activeSentence = jailingManager.getActiveSentence(targetId);
        long remainingMs = jailingManager.getRemainingSentenceMs(targetId).orElse(0L);

        JailSentenceMenuConfig config = new JailSentenceMenuConfig(
                plugin.getJailMenuConfigProvider().getJailSentenceMenuConfig(),
                buildPlaceholders(targetName, remainingMs, activeSentence.orElse(null))
        );

        if (activeSentence.isEmpty() || remainingMs <= 0) {
            Component notServing = config.getNotServing();
            // An unfilled template renders empty and the command would answer with silence;
            // a command must always respond, so fall back to a plain default.
            if (PlainTextComponentSerializer.plainText().serialize(notServing).isBlank()) {
                notServing = Component.text(targetName + " has no active sentence.", NamedTextColor.YELLOW);
            }
            sender.sendMessage(notServing);
            return;
        }

        JailSentenceMenu.SentenceState state = resolveState(targetId, activeSentence.get().getServing());

        if (sender instanceof Player viewer) {
            Dialog dialog = DialogFactory.create(new JailSentenceMenu(config, state));
            if (dialog != null) {
                viewer.showDialog(dialog);
            }
            return;
        }

        // Console: text summary instead of a dialog.
        var row = activeSentence.get();
        Messages.send(sender, MessageKeys.SENTENCE_HEADER, Messages.value("prisoner", targetName));
        Messages.send(sender, MessageKeys.SENTENCE_STATUS, Messages.markup("status", stateLabel(state)));
        Messages.send(sender, MessageKeys.SENTENCE_REMAINING, Messages.value("remaining", DurationUtil.format(remainingMs)));
        Messages.send(sender, MessageKeys.SENTENCE_JAIL,
                Messages.value("jail", row.getJailRegionIdentifier() != null ? row.getJailRegionIdentifier() : "unknown"));
        Messages.send(sender, MessageKeys.SENTENCE_REASON,
                Messages.value("reason", row.getReason() != null ? row.getReason() : "none recorded"));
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

    private @NotNull JailSentenceMenu.SentenceState resolveState(@NotNull UUID targetId, Boolean serving) {
        Player targetOnline = Bukkit.getPlayer(targetId);
        if (targetOnline != null
                && plugin.getJailingManager().getFugitiveManager().isFugitive(targetOnline)) {
            return JailSentenceMenu.SentenceState.FUGITIVE;
        }
        return Boolean.TRUE.equals(serving)
                ? JailSentenceMenu.SentenceState.SERVING
                : JailSentenceMenu.SentenceState.PAUSED;
    }

    private @NotNull Map<String, String> buildPlaceholders(
            @NotNull String targetName,
            long remainingMs,
            @Nullable JailHistoryDao row
    ) {
        // Read each nullable column once: re-calling the accessor after the null check leaves the
        // value unproven for the compiler, and the sentence length would unbox unchecked.
        Long sentenceLengthMs = row == null ? null : row.getSentenceLengthMs();
        String jailRegion = row == null ? null : row.getJailRegionIdentifier();
        String reason = row == null ? null : row.getReason();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", targetName);
        placeholders.put("%remaining_time%", DurationUtil.format(remainingMs));
        placeholders.put("%total_time%", DurationUtil.format(sentenceLengthMs != null ? sentenceLengthMs : 0L));
        placeholders.put("%jail_name%", jailRegion != null ? jailRegion : "unknown");
        placeholders.put("%reason%", reason != null ? reason : "N/A");
        return placeholders;
    }
}
