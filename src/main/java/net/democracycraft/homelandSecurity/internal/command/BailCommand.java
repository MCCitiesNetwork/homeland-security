package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.BailConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.BailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.BailMenu;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailHistoryRow;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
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
                .permission(CommandPlayers.anyOf(BailMenu.MAY_PAY.any()))
                // A free string rather than a player parser: bail may be paid for somebody who is
                // offline, or who has never joined, and PlayerTargetResolver reaches Mojang for them.
                // Prisoners are suggested only to a sender who may pay somebody else's bail.
                .optional("player", StringParser.stringParser(), CommandPlayers.prisonerNamesFor(
                        sender -> BailMenu.MAY_PAY.allows(sender, false), plugin::getJailingManager))
                .handler(this::execute)
                .build();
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
            if (!BailMenu.MAY_PAY.allows(sender, true)) {
                Messages.send(sender, MessageKeys.BAIL_OWN_NO_PERMISSION);
                return;
            }
            showBail(sender, player.getUniqueId(), player.getName());
            return;
        }

        // Paying for somebody else is the wider permission.
        if (!BailMenu.MAY_PAY.allows(sender, false)) {
            Messages.send(sender, MessageKeys.BAIL_OTHERS_NO_PERMISSION);
            return;
        }

        String typed = target.get();
        CommandPlayers.withTarget(plugin, sender, typed, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED,
                resolved -> showBail(sender, resolved.uniqueIdentifier(), resolved.name()));
    }

    private void showBail(@NotNull CommandSender sender, @NotNull UUID prisonerId, @NotNull String prisonerName) {
        JailingManager jailingManager = plugin.getJailingManager();

        long remainingMs = jailingManager.getRemainingSentenceMs(prisonerId).orElse(0L);
        JailHistoryRow row = jailingManager.getActiveSentence(prisonerId).orElse(null);
        OptionalDouble price = plugin.getBailService().calculateBail(prisonerId);

        BailConfig bailConfig = bailConfig();
        String payerName = sender.getName();
        String amountText = bailConfig == null || price.isEmpty() ? "" : bailConfig.formatAmount(price.getAsDouble());

        BailMenuConfig menuConfig = new BailMenuConfig(
                plugin.getJailMenuConfigProvider().getBailMenuConfig(),
                buildPlaceholders(prisonerName, payerName, remainingMs, amountText, bailConfig, row)
        );

        if (bailConfig == null || !bailConfig.isOperational()) {
            sender.sendMessage(orFallback(menuConfig.bailsDisabledMessage(),
                    Component.text("Bails are not available right now.", NamedTextColor.YELLOW)));
            return;
        }

        if (price.isEmpty() || remainingMs <= 0) {
            sender.sendMessage(orFallback(menuConfig.notJailedMessage(),
                    Component.text(prisonerName + " has no sentence to pay off.", NamedTextColor.YELLOW)));
            return;
        }

        if (sender instanceof Player viewer) {
            BailMenu.open(plugin, menuConfig, viewer, prisonerId);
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
            @Nullable JailHistoryRow row
    ) {
        // A prisoner with no jail row on record still gets a screen, with the fallbacks below.
        String jailRegion = row == null ? null : row.jailRegionIdentifier();
        String reason = row == null ? null : row.reason();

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
