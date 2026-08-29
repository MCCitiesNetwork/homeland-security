package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;


public class ScannerAdminCommandModule implements SubModule {
    private final HomelandSecurity plugin;

    public ScannerAdminCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "scanner";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Adds or removes an investigation scanner at the targeted block");
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        return switch (args.length) { // switch for more possible behavior
            case 1 -> List.of("add", "remove");
            default -> List.of();
        };
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by players.").color(NamedTextColor.RED));
            return true;
        }

        if (args.length == 0 || args[0].isBlank()) {
            sender.sendMessage(Component.text("Please specify a subcommand: add/remove").color(NamedTextColor.RED));
            return true;
        }

        var aimingBlock = player.getTargetBlockExact(5);

        if (aimingBlock == null) {
            sender.sendMessage(Component.text("You must be looking at a block within 5 blocks to use this command.").color(NamedTextColor.RED));
            return true;
        }



        var arg = args[0];
        Location blockLocation = aimingBlock.getLocation();

        if (arg.equalsIgnoreCase("add")) {
            if (plugin.getInvestigationScannerLocations().contains(blockLocation)) {
                sender.sendMessage(Component.text("There is already a scanner at that location.").color(NamedTextColor.RED));
                return true;
            }

            sender.sendMessage(Component.text("Adding scanner location...").color(NamedTextColor.YELLOW));

            // registerAsync chains insert then cache-add, so the new scanner is active the moment
            // the success message arrives. Re-fetching from the database here would race the insert
            // and reload the cache without the new row.
            plugin.getInvestigationScannerLocations().registerAsync(blockLocation)
                    .thenAccept(freshUuid ->
                            plugin.getServer().getScheduler().runTask(plugin, () ->
                                    sender.sendMessage(Component.text(
                                            "Scanner location added with UUID: " + freshUuid
                                                    + " at " + blockLocation.getBlockX()
                                                    + ", " + blockLocation.getBlockY()
                                                    + ", " + blockLocation.getBlockZ()
                                    ).color(NamedTextColor.GREEN))
                            )
                    )
                    .exceptionally(ex -> {
                        plugin.getServer().getScheduler().runTask(plugin, () ->
                                sender.sendMessage(Component.text("Failed to add scanner location: " + ex.getMessage()).color(NamedTextColor.RED))
                        );
                        return null;
                    });

        } else if (arg.equalsIgnoreCase("remove")) {
            sender.sendMessage(Component.text("Removing scanner location...").color(NamedTextColor.YELLOW));

            plugin.getInvestigationScannerLocations().unregisterAsync(blockLocation)
                    .thenAccept(removed ->
                            plugin.getServer().getScheduler().runTask(plugin, () -> {
                                if (removed) {
                                    sender.sendMessage(Component.text(
                                            "Scanner location removed at "
                                                    + blockLocation.getBlockX() + ", "
                                                    + blockLocation.getBlockY() + ", "
                                                    + blockLocation.getBlockZ()
                                    ).color(NamedTextColor.GREEN));
                                } else {
                                    sender.sendMessage(Component.text("No scanner found at that location.").color(NamedTextColor.RED));
                                }
                            })
                    )
                    .exceptionally(ex -> {
                        plugin.getServer().getScheduler().runTask(plugin, () ->
                                sender.sendMessage(Component.text("Error during removal: " + ex.getMessage()).color(NamedTextColor.RED))
                        );
                        return null;
                    });

        } else {
            sender.sendMessage(Component.text("Unknown subcommand: " + arg).color(NamedTextColor.RED));
            sender.sendMessage(Component.text("Please specify a valid subcommand: add/remove").color(NamedTextColor.RED));
        }

        return true;
    }

    @Override
    public @NotNull String getPermission() {
        return HomelandSecurityPermission.ADMIN_SCANNER_MANAGE.getPermission();
    }
}
