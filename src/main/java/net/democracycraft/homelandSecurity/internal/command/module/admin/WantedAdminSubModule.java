package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public class WantedAdminSubModule implements SubModule {

    private static final String PERMISSION = "democracycrime.admin.tools";

    private final HomelandSecurity plugin;

    public WantedAdminSubModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "wanted";
    }

    @Override
    public int getMinArgs() {
        return 3; // player action amount
    }

    @Override
    public @NotNull String getPermission() {
        return PERMISSION;
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        return switch (args.length) {
            case 1 -> getOnlinePlayerNames(args[0]);
            case 2 -> Stream.of("add", "remove", "set")
                    .filter(s -> s.startsWith(args[1].toLowerCase()))
                    .toList();
            default -> List.of();
        };
    }

    private List<String> getOnlinePlayerNames(String partial) {
        return Bukkit.getOnlinePlayers().stream()
                .map(org.bukkit.entity.Player::getName)
                .filter(name -> name.toLowerCase().startsWith(partial.toLowerCase()))
                .toList();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length < 3) {
            sendUsage(sender);
            return false;
        }

        String playerArg = args[0];
        String operation = args[1].toLowerCase();
        String amountStr = args[2];

        int amount;
        try {
            amount = Integer.parseInt(amountStr);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Invalid amount: " + amountStr, NamedTextColor.RED));
            return false;
        }

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                sender.sendMessage(Component.text("Player not found: " + playerArg, NamedTextColor.RED));
                return;
            }

            plugin.getPlayerRecordManager().getOrCreateCriminalRecord(uuid).thenAccept(record -> {
                int oldLevel = record.getWantedLevel();

                switch (operation) {
                    case "add":
                        record.addWantedLevel(amount);
                        break;
                    case "remove":
                        record.removeWantedLevel(amount);
                        break;
                    case "set":
                        int diff = amount - oldLevel;
                        if (diff > 0) {
                            record.addWantedLevel(diff);
                        } else if (diff < 0) {
                            record.removeWantedLevel(-diff);
                        }
                        break;
                    default:
                        sender.sendMessage(Component.text("Invalid operation: " + operation + ". Use add, remove, or set.", NamedTextColor.RED));
                        return;
                }

                int newLevel = record.getWantedLevel();

                plugin.getPlayerRecordManager().saveCriminalRecord(record).thenRun(() ->
                    sender.sendMessage(Component.text("Wanted level updated for " + playerArg + ": " + oldLevel + " -> " + newLevel, NamedTextColor.GREEN))
                );
            });
        });

        return true;
    }

    private CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        try {
            return CompletableFuture.completedFuture(UUID.fromString(playerArg));
        } catch (IllegalArgumentException ignored) {
            // Not a UUID
        }

        var onlinePlayer = Bukkit.getPlayerExact(playerArg);
        if (onlinePlayer != null) {
            return CompletableFuture.completedFuture(onlinePlayer.getUniqueId());
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerArg);
        if (offlinePlayer.hasPlayedBefore() || offlinePlayer.isOnline()) {
            return CompletableFuture.completedFuture(offlinePlayer.getUniqueId());
        }

        return CompletableFuture.completedFuture(null);
    }

    private void sendUsage(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("Usage: /hs admin wanted <player> <add|remove|set> <amount>", NamedTextColor.RED));
    }
}
