package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.List;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * The processing-room guide.
 * <ul>
 *   <li>{@code /hs processing} - pick a processing room from the list (nearest first) and start
 *       the compass action bar towards it</li>
 *   <li>{@code /hs processing gps cancel} - call the guide off ({@code off} still works)</li>
 * </ul>
 */
public final class ProcessingCommand {

    private ProcessingCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull JailHost plugin) {
        Command<CommandSourceStack> cancel = context -> cancelGuide(plugin, context);
        commands.hs().then(Commands.literal("processing")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.JAIL_PROCESSING_GPS))
                .executes(context -> openRoomList(plugin, context))
                .then(Commands.literal("gps")
                        .then(Commands.literal("cancel").executes(cancel))
                        .then(Commands.literal("off").executes(cancel))));
        commands.help("/hs processing", "Guides you to a processing room", HomelandSecurityPermission.JAIL_PROCESSING_GPS).playersOnly();
        commands.help("/hs processing gps cancel", "Cancels the processing room guide", HomelandSecurityPermission.JAIL_PROCESSING_GPS)
                .playersOnly();
    }

    private static int cancelGuide(@NotNull JailHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> asOfficer = officer(context);
        if (asOfficer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player officer = asOfficer.get();

        boolean wasGuiding = plugin.processingGuideManager().stopGuide(officer.getUniqueId());
        Messages.send(officer, wasGuiding ? MessageKeys.PROCESSING_GUIDE_OFF : MessageKeys.PROCESSING_GUIDE_NOT_RUNNING);
        return Command.SINGLE_SUCCESS;
    }

    private static int openRoomList(@NotNull JailHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> asOfficer = officer(context);
        if (asOfficer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player officer = asOfficer.get();

        List<Region> rooms = new ArrayList<>(plugin.policeRegionManager().getPoliceRegions(PoliceFlagType.PROCESSING_ROOM));
        if (rooms.isEmpty()) {
            Messages.send(officer, MessageKeys.PROCESSING_NO_ROOMS);
            return Command.SINGLE_SUCCESS;
        }

        ProcessingRoomListMenu.open(plugin, officer, rooms);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * The guide is a compass on the officer's own screen, so there is nobody to guide when the
     * console runs it.
     */
    private static @NotNull Optional<Player> officer(@NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (sender instanceof Player officer) {
            return Optional.of(officer);
        }
        Messages.send(sender, MessageKeys.PROCESSING_PLAYERS_ONLY);
        return Optional.empty();
    }
}
