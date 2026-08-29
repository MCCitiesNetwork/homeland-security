package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public class WantedAdminSubModule implements SubModule {

    private static final String PERMISSION = HomelandSecurityPermission.ADMIN_TOOLS.getPermission();

    private final HomelandSecurity plugin;

    public WantedAdminSubModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "wanted";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Adds, removes or sets a player's wanted level");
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
                .map(Player::getName)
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

        if (amount < 0) {
            sender.sendMessage(Component.text("Amount must be 0 or higher. Use the remove operation to lower a level.", NamedTextColor.RED));
            return false;
        }

        if (!operation.equals("add") && !operation.equals("remove") && !operation.equals("set")) {
            sender.sendMessage(Component.text("Invalid operation: " + operation + ". Use add, remove, or set.", NamedTextColor.RED));
            return false;
        }

        String actorIdentifier = sender instanceof Player playerSender
                ? "player:" + playerSender.getName()
                : "admin:console";

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                sender.sendMessage(Component.text("Player not found: " + playerArg, NamedTextColor.RED));
                return;
            }

            plugin.getPlayerRecordManager().getOrCreateCriminalRecord(uuid)
                    // The wanted mutation fires WantedLevelChangedEvent, so it runs on the main thread.
                    .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                        int oldLevel = record.getWantedLevel();
                        int delta = switch (operation) {
                            case "add" -> amount;
                            case "remove" -> -amount;
                            default -> amount - oldLevel; // set
                        };

                        record.recordWantedLevelChange(actorIdentifier, "Admin wanted " + operation, null, delta);

                        int newLevel = record.getWantedLevel();

                        plugin.getPlayerRecordManager().saveCriminalRecord(record)
                                .thenRun(() -> sender.sendMessage(Component.text(
                                        "Wanted level updated for " + playerArg + ": " + oldLevel + " -> " + newLevel, NamedTextColor.GREEN)))
                                .exceptionally(ex -> {
                                    sender.sendMessage(Component.text("Failed to save wanted level: " + ex.getMessage(), NamedTextColor.RED));
                                    return null;
                                });
                    }))
                    .exceptionally(ex -> {
                        sender.sendMessage(Component.text("Failed to load criminal record: " + ex.getMessage(), NamedTextColor.RED));
                        return null;
                    });
        }).exceptionally(ex -> {
            sender.sendMessage(Component.text("Failed to resolve player: " + ex.getMessage(), NamedTextColor.RED));
            return null;
        });

        return true;
    }

    private CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        return PlayerTargetResolver.resolve(plugin, playerArg)
                .thenApply(target -> target != null ? target.uniqueIdentifier() : null);
    }

    private void sendUsage(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("Usage: /hs admin wanted <player> <add|remove|set> <amount>", NamedTextColor.RED));
    }
}
