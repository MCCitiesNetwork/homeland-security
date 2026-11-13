package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.CommandPlayers;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs admin scanner add|remove} - registers or unregisters an investigation scanner at the
 * block the sender is looking at.
 * <p>
 * The two actions are literals rather than one argument the handler switches on, so an unknown
 * action is a syntax error Cloud reports against the real command shape instead of a message the
 * handler has to write.
 */
public record ScannerAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    /** How far the sender may stand from the block they are pointing at. The Scanners screen uses it too. */
    public static final int TARGET_BLOCK_RANGE = 5;

    public ScannerAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> scanner = builder
                .literal("admin")
                .literal("scanner")
                // Scanner management carries its own permission on top of the admin gate, the way
                // the old sub-module was reachable only through both.
                .permission(Permission.allOf(
                        Permission.permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission()),
                        Permission.permission(HomelandSecurityPermission.ADMIN_SCANNER_MANAGE.getPermission())));

        return List.of(
                scanner.literal("add")
                        .commandDescription(Description.of("Adds an investigation scanner at the targeted block"))
                        .handler(this::add)
                        .build(),
                scanner.literal("remove")
                        .commandDescription(Description.of("Removes the investigation scanner at the targeted block"))
                        .handler(this::remove)
                        .build()
        );
    }

    private void add(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Location blockLocation = targetedBlock(sender);
        if (blockLocation == null) {
            return;
        }

        if (plugin.getInvestigationScannerLocations().contains(blockLocation)) {
            Messages.send(sender, MessageKeys.ADMIN_SCAN_ALREADY_THERE);
            return;
        }

        Messages.send(sender, MessageKeys.ADMIN_SCAN_ADDING);

        // registerAsync chains insert then cache-add, so the new scanner is active the moment
        // the success message arrives. Re-fetching from the database here would race the insert
        // and reload the cache without the new row.
        plugin.getInvestigationScannerLocations().registerAsync(blockLocation)
                .thenAccept(_ ->
                        plugin.getServer().getScheduler().runTask(plugin, () ->
                                Messages.send(sender, MessageKeys.ADMIN_SCAN_ADDED,
                                        Messages.value("x", String.valueOf(blockLocation.getBlockX())),
                                        Messages.value("y", String.valueOf(blockLocation.getBlockY())),
                                        Messages.value("z", String.valueOf(blockLocation.getBlockZ())))
                        )
                )
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.ADMIN_SCAN_ADD_FAILED, Messages.value("error", Failures.messageOf(ex)))
                    );
                    return null;
                });
    }

    private void remove(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Location blockLocation = targetedBlock(sender);
        if (blockLocation == null) {
            return;
        }

        Messages.send(sender, MessageKeys.ADMIN_SCAN_REMOVING);

        plugin.getInvestigationScannerLocations().unregisterAsync(blockLocation)
                .thenAccept(removed ->
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (removed) {
                                Messages.send(sender, MessageKeys.ADMIN_SCAN_REMOVED,
                                        Messages.value("x", String.valueOf(blockLocation.getBlockX())),
                                        Messages.value("y", String.valueOf(blockLocation.getBlockY())),
                                        Messages.value("z", String.valueOf(blockLocation.getBlockZ())));
                            } else {
                                Messages.send(sender, MessageKeys.ADMIN_SCAN_NONE_THERE);
                            }
                        })
                )
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.ADMIN_SCAN_REMOVE_FAILED, Messages.value("error", Failures.messageOf(ex)))
                    );
                    return null;
                });
    }

    /**
     * The block the sender is pointing at, or null once the sender has been told why there is
     * none - the console has no view, and a player may be aiming at open air.
     */
    private @Nullable Location targetedBlock(@NotNull CommandSender sender) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_SCAN_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return null;
        }
        Player player = asPlayer.get();

        Block aimingBlock = player.getTargetBlockExact(TARGET_BLOCK_RANGE);
        if (aimingBlock == null) {
            Messages.send(sender, MessageKeys.ADMIN_SCAN_LOOK_AT_BLOCK);
            return null;
        }
        return aimingBlock.getLocation();
    }
}
