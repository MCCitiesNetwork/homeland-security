package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs player <name>} - opens a player's file for staff.
 * <p>
 * The name is resolved the way {@code /hs record} resolves a target: online, a UUID, the offline
 * cache, then a lookup for an account never seen here, off the main thread.
 */
public final class PlayerFileCommand {

    private static final @NotNull String TARGET = "player";

    private PlayerFileCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull RecordHost plugin) {
        commands.hs().then(Commands.literal("player")
                .requires(CommandGates.anyOf(PlayerFileMenu.PERMISSION))
                // A name, not an online player: the resolver accepts UUIDs and accounts that have never
                // joined this server, which no Bukkit player argument would match.
                .then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(CommandPlayers.onlineNamesFor(PlayerFileMenu.PERMISSION))
                        .executes(context -> execute(plugin, context))));
        commands.help("/hs player <player>",
                "Opens a player's file: their record, cases, debts and the staff actions you may use",
                PlayerFileMenu.PERMISSION).playersOnly();
    }

    private static int execute(@NotNull RecordHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(CommandArguments.sender(context), MessageKeys.RECORD_FILE_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player viewer = asPlayer.get();
        CommandPlayers.withTarget(plugin, viewer, CommandArguments.string(context, TARGET),
                target -> PlayerFileMenu.open(viewer, plugin, target.uniqueIdentifier(), target.name(),
                        MenuNavigator.Placement.ROOT));
        return Command.SINGLE_SUCCESS;
    }
}
