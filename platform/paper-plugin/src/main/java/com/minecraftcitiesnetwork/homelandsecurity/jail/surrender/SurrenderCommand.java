package com.minecraftcitiesnetwork.homelandsecurity.jail.surrender;

import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * {@code /hs surrender} - opens the dialog to turn yourself in, for a wanted player standing in a
 * police processing room.
 * <p>
 * No target argument, and there never will be one: surrendering is something only you can do for
 * yourself. Handing somebody else in is an arrest, and that already has a flow.
 * <p>
 * The command is a convenience, not a second way in. Walking into the room offers the dialog
 * already; this is for the player who dismissed it, or who wants it back without stepping outside
 * and in again. It refuses from anywhere else, which is the whole design: a surrender is a journey
 * to the police station, not a keystroke that erases a manhunt from wherever you are hiding.
 */
public final class SurrenderCommand {

    private SurrenderCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull JailHost plugin) {
        commands.hs().then(Commands.literal("surrender")
                .requires(CommandGates.anyOf(SurrenderConfirmMenu.PERMISSION))
                .executes(context -> execute(plugin, context)));
        commands.help("/hs surrender", "Turns yourself in at the processing room you are standing in",
                SurrenderConfirmMenu.PERMISSION).playersOnly();
    }

    private static int execute(@NotNull JailHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.SURRENDER_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return Command.SINGLE_SUCCESS;
        }

        Optional<SurrenderService> service = plugin.findSurrenderService();
        if (service.isEmpty()) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return Command.SINGLE_SUCCESS;
        }
        SurrenderService surrenderService = service.orElseThrow();

        // Spoken, unlike the walk-in: somebody who typed this asked a question and is owed an answer.
        surrenderService.processingRoomAt(player).ifPresentOrElse(
                processingRoom -> SurrenderConfirmMenu.open(plugin, player, processingRoom, false),
                () -> Messages.send(player, MessageKeys.SURRENDER_NOT_IN_PROCESSING_ROOM));
        return Command.SINGLE_SUCCESS;
    }
}
