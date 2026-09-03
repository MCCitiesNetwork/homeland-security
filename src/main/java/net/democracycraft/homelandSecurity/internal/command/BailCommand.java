package net.democracycraft.homelandSecurity.internal.command;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.BailConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.BailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.BailMenu;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDao;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * {@code /hs bail [player]} - quotes a prisoner's bail and, for a player, opens the dialog to pay it.
 * <p>
 * The target is optional because the common case is a prisoner paying their own way out; naming
 * somebody else is the wider, separately permissioned act.
 */
public record BailCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    public BailCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("bail")
                .commandDescription(Description.of("Pays your own or another prisoner's bail"))
                // Any-of gate only: which of the two nodes is actually required depends on whether
                // a target was named, so the self/other split is decided in the handler.
                .permission(Permission.anyOf(
                        Permission.permission(HomelandSecurityPermission.JAIL_BAIL.getPermission()),
                        Permission.permission(HomelandSecurityPermission.JAIL_BAIL_SELF.getPermission())))
                // A free string rather than a player parser: bail may be paid for somebody who is
                // offline, or who has never joined, and PlayerTargetResolver reaches Mojang for them.
                .optional("player", StringParser.stringParser(), SuggestionProvider.blocking(this::suggestPrisoners))
                .handler(this::execute)
                .build();
    }

    private @NotNull Iterable<@NotNull Suggestion> suggestPrisoners(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        if (!HomelandSecurityPermission.JAIL_BAIL.has(context.sender().source())) {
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
        for (Player online : plugin.getServer().getOnlinePlayers()) {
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
                        Messages.value("usage", "/hs bail <player>"));
                return;
            }
            if (!HomelandSecurityPermission.JAIL_BAIL_SELF.has(sender)
                    && !HomelandSecurityPermission.JAIL_BAIL.has(sender)) {
                Messages.send(sender, MessageKeys.BAIL_OWN_NO_PERMISSION);
                return;
            }
            showBail(sender, player.getUniqueId(), player.getName());
            return;
        }

        // Paying for somebody else is the wider permission.
        if (!HomelandSecurityPermission.JAIL_BAIL.has(sender)) {
            Messages.send(sender, MessageKeys.BAIL_OTHERS_NO_PERMISSION);
            return;
        }

        String typed = target.get();
        PlayerTargetResolver.resolve(plugin, typed)
                .thenAccept(resolved -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (resolved == null) {
                        Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", typed));
                        return;
                    }
                    showBail(sender, resolved.uniqueIdentifier(), resolved.name());
                }))
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED,
                                    Messages.value("error", ex.getMessage())));
                    return null;
                });
    }

    private void showBail(@NotNull CommandSender sender, @NotNull UUID prisonerId, @NotNull String prisonerName) {
        JailingManager jailingManager = plugin.getJailingManager();

        long remainingMs = jailingManager.getRemainingSentenceMs(prisonerId).orElse(0L);
        JailHistoryDao row = jailingManager.getActiveSentence(prisonerId).orElse(null);
        OptionalDouble price = plugin.getBailService().calculateBail(prisonerId);

        BailConfig bailConfig = bailConfig();
        String payerName = sender.getName();
        String amountText = bailConfig == null || price.isEmpty() ? "" : bailConfig.formatAmount(price.getAsDouble());

        BailMenuConfig menuConfig = new BailMenuConfig(
                plugin.getJailMenuConfigProvider().getBailMenuConfig(),
                buildPlaceholders(prisonerName, payerName, remainingMs, amountText, bailConfig, row)
        );

        if (bailConfig == null || !bailConfig.isOperational()) {
            sender.sendMessage(orFallback(menuConfig.getBailsDisabledMessage(),
                    Component.text("Bails are not available right now.", NamedTextColor.YELLOW)));
            return;
        }

        if (price.isEmpty() || remainingMs <= 0) {
            sender.sendMessage(orFallback(menuConfig.getNotJailedMessage(),
                    Component.text(prisonerName + " has no sentence to pay off.", NamedTextColor.YELLOW)));
            return;
        }

        if (sender instanceof Player viewer) {
            Dialog dialog = DialogFactory.create(
                    new BailMenu(menuConfig, plugin, prisonerId, prisonerName));
            if (dialog != null) {
                viewer.showDialog(dialog);
            }
            return;
        }

        // Console cannot pay, so it just gets the quote.
        Messages.send(sender, MessageKeys.BAIL_HEADER, Messages.value("prisoner", prisonerName));
        Messages.send(sender, MessageKeys.BAIL_REMAINING, Messages.value("remaining", DurationUtil.format(remainingMs)));
        Messages.send(sender, MessageKeys.BAIL_PRICE, Messages.value("amount", amountText));
    }

    private @NotNull Map<String, String> buildPlaceholders(
            @NotNull String prisonerName,
            @NotNull String payerName,
            long remainingMs,
            @NotNull String amountText,
            @Nullable BailConfig bailConfig,
            @Nullable JailHistoryDao row
    ) {
        // Read each nullable column once: the accessors are DAO proxies.
        String jailRegion = row == null ? null : row.getJailRegionIdentifier();
        String reason = row == null ? null : row.getReason();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", prisonerName);
        placeholders.put("%payer_name%", payerName);
        placeholders.put("%remaining_time%", DurationUtil.format(remainingMs));
        placeholders.put("%amount%", amountText);
        placeholders.put("%symbol%", bailConfig == null ? "" : bailConfig.getCurrencySymbol());
        placeholders.put("%jail_name%", jailRegion != null ? jailRegion : "unknown");
        placeholders.put("%reason%", reason != null ? reason : "N/A");
        return placeholders;
    }

    private @NotNull Component orFallback(@Nullable Component configured, @NotNull Component fallback) {
        return configured != null ? configured : fallback;
    }

    private @Nullable BailConfig bailConfig() {
        try {
            return plugin.getBailConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
