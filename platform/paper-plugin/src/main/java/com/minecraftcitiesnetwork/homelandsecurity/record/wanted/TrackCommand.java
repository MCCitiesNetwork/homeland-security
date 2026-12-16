package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs track cancel} - calls off the wanted-player tracking compass.
 * <p>
 * Tracking starts from the wanted list; this command exists so an officer can call off a hunt
 * without reopening the screen that started it.
 * <p>
 * Cancel, not off: a track is a thing an officer began and can abandon, not a setting that stays
 * how it was left. {@code off} is kept as a second word so the old spelling still works.
 */
public final class TrackCommand {

    private TrackCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull RecordHost plugin) {
        Command<CommandSourceStack> cancel = context -> cancelTracking(plugin, context);
        commands.hs().then(Commands.literal("track")
                .then(Commands.literal("cancel")
                        .requires(CommandGates.anyOf(HomelandSecurityPermission.OFFICER))
                        .executes(cancel))
                .then(Commands.literal("off")
                        .requires(CommandGates.anyOf(HomelandSecurityPermission.OFFICER))
                        .executes(cancel)));
        commands.help("/hs track cancel", "Cancels the track you were following", HomelandSecurityPermission.OFFICER).playersOnly();
    }

    private static int cancelTracking(@NotNull RecordHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        // Same reason as the processing guide: the compass is an action bar on a screen.
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(CommandArguments.sender(context), MessageKeys.PROCESSING_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player officer = asPlayer.get();

        boolean wasTracking = plugin.playerTrackingManager().stopTracking(officer.getUniqueId());
        Messages.send(officer, wasTracking ? MessageKeys.TRACKING_STOPPED : MessageKeys.TRACKING_NOT_RUNNING);
        return Command.SINGLE_SUCCESS;
    }
}
