package net.democracycraft.homelandSecurity.internal.command.module;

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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * Command module for paying jail bails.
 * <p>
 * Usage:
 * <ul>
 *   <li>/hs bail - pay your own bail (players only)</li>
 *   <li>/hs bail &lt;player&gt; - pay somebody else's bail</li>
 * </ul>
 */
public class BailCommandModule implements CommandModule {

    private final HomelandSecurity plugin;

    public BailCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "bail";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Pays your own or another prisoner's bail");
    }

    @Override
    public int getMinArgs() {
        return 0;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        // Any-of gate; the self/other distinction is enforced per branch in execute.
        return List.of(
                HomelandSecurityPermission.JAIL_BAIL.getPermission(),
                HomelandSecurityPermission.JAIL_BAIL_SELF.getPermission()
        );
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length != 1 || !HomelandSecurityPermission.JAIL_BAIL.has(sender)) {
            return List.of();
        }

        JailingManager jailingManager;
        try {
            jailingManager = plugin.getJailingManager();
        } catch (IllegalStateException notReady) {
            return List.of(); // tab-completing before lateInit finished must not throw
        }

        String partial = args[0].toLowerCase();
        return plugin.getServer().getOnlinePlayers().stream()
                .filter(player -> jailingManager.isJailed(player.getUniqueId()))
                .map(Player::getName)
                .filter(name -> name.toLowerCase().startsWith(partial))
                .toList();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!plugin.isInvestigationManagerReady()) {
            sender.sendMessage(Component.text("The jail system is still loading. Please wait...", NamedTextColor.YELLOW));
            return false;
        }

        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text("Console must specify a player: /hs bail <player>", NamedTextColor.RED));
                return false;
            }
            if (!HomelandSecurityPermission.JAIL_BAIL_SELF.has(sender)
                    && !HomelandSecurityPermission.JAIL_BAIL.has(sender)) {
                sender.sendMessage(Component.text("You don't have permission to pay your own bail.", NamedTextColor.RED));
                return false;
            }
            showBail(sender, player.getUniqueId(), player.getName());
            return true;
        }

        // Paying for somebody else is the wider permission.
        if (!HomelandSecurityPermission.JAIL_BAIL.has(sender)) {
            sender.sendMessage(Component.text("You may only pay your own bail.", NamedTextColor.RED));
            return false;
        }

        PlayerTargetResolver.resolve(plugin, args[0])
                .thenAccept(target -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (target == null) {
                        sender.sendMessage(Component.text("Player not found: " + args[0], NamedTextColor.RED));
                        return;
                    }
                    showBail(sender, target.uniqueIdentifier(), target.name());
                }))
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            sender.sendMessage(Component.text("Failed to resolve player: " + ex.getMessage(), NamedTextColor.RED)));
                    return null;
                });
        return true;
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
        sender.sendMessage(Component.text("=== Bail for " + prisonerName + " ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("Remaining: " + DurationUtil.format(remainingMs), NamedTextColor.WHITE));
        sender.sendMessage(Component.text("Price: " + amountText, NamedTextColor.YELLOW));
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
