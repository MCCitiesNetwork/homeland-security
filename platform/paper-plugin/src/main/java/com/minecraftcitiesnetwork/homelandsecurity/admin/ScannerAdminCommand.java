package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * {@code /hs admin scanner add|remove} - registers or unregisters an investigation scanner at the
 * block the sender is looking at.
 * <p>
 * The two actions are literals rather than one argument the handler switches on, so an unknown
 * action is a syntax error Brigadier reports against the real command shape instead of a message the
 * handler has to write.
 */
public final class ScannerAdminCommand {

    /** How far the sender may stand from the block they are pointing at. The Scanners screen uses it too. */
    public static final int TARGET_BLOCK_RANGE = 5;

    private static final @NotNull List<HomelandSecurityPermission> PERMISSIONS =
            List.of(HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.ADMIN_SCANNER_MANAGE);

    private ScannerAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.admin().then(Commands.literal("scanner")
                // Scanner management carries its own permission on top of the admin gate, the way
                // the old sub-module was reachable only through both.
                .requires(CommandGates.allOf(PERMISSIONS))
                .then(Commands.literal("add")
                        .executes(context -> add(plugin, context)))
                .then(Commands.literal("remove")
                        .executes(context -> remove(plugin, context))));
        commands.helpAllOf("/hs admin scanner add", "Adds an investigation scanner at the targeted block", PERMISSIONS).playersOnly();
        commands.helpAllOf("/hs admin scanner remove", "Removes the investigation scanner at the targeted block", PERMISSIONS).playersOnly();
    }

    private static int add(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<Location> targeted = targetedBlock(sender);
        if (targeted.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Location blockLocation = targeted.orElseThrow();

        if (plugin.investigationScannerLocations().contains(blockLocation)) {
            Messages.send(sender, MessageKeys.ADMIN_SCAN_ALREADY_THERE);
            return Command.SINGLE_SUCCESS;
        }

        Messages.send(sender, MessageKeys.ADMIN_SCAN_ADDING);

        // registerAsync chains insert then cache-add, so the new scanner is active the moment
        // the success message arrives. Re-fetching from the database here would race the insert
        // and reload the cache without the new row.
        plugin.investigationScannerLocations().registerAsync(blockLocation)
                .thenAccept(_ ->
                        plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () ->
                                Messages.send(sender, MessageKeys.ADMIN_SCAN_ADDED,
                                        Messages.value("x", String.valueOf(blockLocation.getBlockX())),
                                        Messages.value("y", String.valueOf(blockLocation.getBlockY())),
                                        Messages.value("z", String.valueOf(blockLocation.getBlockZ())))
                        )
                )
                .exceptionally(ex -> {
                    plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () ->
                            Messages.send(sender, MessageKeys.ADMIN_SCAN_ADD_FAILED, Messages.value("error", Failures.messageOf(ex)))
                    );
                    return null;
                });
        return Command.SINGLE_SUCCESS;
    }

    private static int remove(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<Location> targeted = targetedBlock(sender);
        if (targeted.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Location blockLocation = targeted.orElseThrow();

        Messages.send(sender, MessageKeys.ADMIN_SCAN_REMOVING);

        plugin.investigationScannerLocations().unregisterAsync(blockLocation)
                .thenAccept(removed ->
                        plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () -> {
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
                    plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () ->
                            Messages.send(sender, MessageKeys.ADMIN_SCAN_REMOVE_FAILED, Messages.value("error", Failures.messageOf(ex)))
                    );
                    return null;
                });
        return Command.SINGLE_SUCCESS;
    }

    /**
     * The block the sender is pointing at, or empty once the sender has been told why there is
     * none - the console has no view, and a player may be aiming at open air.
     */
    private static @NotNull Optional<Location> targetedBlock(@NotNull CommandSender sender) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_SCAN_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Optional.empty();
        }
        Player player = asPlayer.get();

        Block aimingBlock = player.getTargetBlockExact(TARGET_BLOCK_RANGE);
        if (aimingBlock == null) {
            Messages.send(sender, MessageKeys.ADMIN_SCAN_LOOK_AT_BLOCK);
            return Optional.empty();
        }
        return Optional.of(aimingBlock.getLocation());
    }
}
