package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.permission.SelfOrOther;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileMenu;

/**
 * {@code /hs record police|criminal [player]} - opens a player's police or criminal record.
 * <p>
 * A player who may read other players' criminal records gets the player file for anybody else,
 * from either kind: it holds both records' cases. Their own record still opens as it did.
 * <p>
 * The record kind is a literal rather than an argument because the two kinds are gated by
 * different permissions, and a literal is the only place a requirement can differ between them.
 */
public final class RecordCommand {

    private static final @NotNull String TARGET = "player";

    private RecordCommand() {
    }

    /** A record kind and the rule its screen reads, which decides who may read it. */
    private enum Kind {
        POLICE("police", PoliceRecordMenu.READ),
        CRIMINAL("criminal", CriminalRecordMenu.READ);

        private final @NotNull String literal;
        private final @NotNull SelfOrOther read;

        Kind(@NotNull String literal, @NotNull SelfOrOther read) {
            this.literal = literal;
            this.read = read;
        }
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull RecordHost plugin) {
        for (Kind kind : Kind.values()) {
            Command<CommandSourceStack> run = context -> execute(plugin, context, kind);
            commands.hs().then(Commands.literal("record")
                    // Which of the two permissions applies depends on whose record was asked for, and
                    // that is only known once the optional argument has parsed - so the node carries
                    // the any-of gate, and the handler makes the exact call.
                    .then(Commands.literal(kind.literal)
                            .requires(CommandGates.anyOf(kind.read.any()))
                            .executes(run)
                            // A name, not an online player: the resolver behind it accepts UUIDs and
                            // accounts that have never joined this server, which no Bukkit player
                            // argument would match. Names are offered only to senders who may read
                            // somebody else's record.
                            .then(Commands.argument(TARGET, StringArgumentType.word())
                                    .suggests(CommandPlayers.onlineNamesFor(kind.read.other()))
                                    .executes(run))));
            commands.help("/hs record " + kind.literal + " [player]", "Views a " + kind.literal + " record", kind.read.any());
        }
    }

    private static int execute(
            @NotNull RecordHost plugin,
            @NotNull CommandContext<CommandSourceStack> context,
            @NotNull Kind kind) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<String> targetArg = CommandArguments.optionalString(context, TARGET);

        // "Your own record" means nothing to a sender that is not a player.
        if (targetArg.isEmpty() && !(sender instanceof Player)) {
            Messages.send(sender, MessageKeys.RECORD_CONSOLE_NEEDS_PLAYER);
            return Command.SINGLE_SUCCESS;
        }

        boolean isOther = targetArg.isPresent()
                && (!(sender instanceof Player) || !sender.getName().equalsIgnoreCase(targetArg.orElseThrow()));
        if (!kind.read.allows(sender, !isOther)) {
            Messages.send(sender, MessageKeys.RECORD_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }

        if (targetArg.isEmpty()) {
            Player self = (Player) sender;
            openRecord(plugin, sender, kind, self.getUniqueId(), self.getName());
            return Command.SINGLE_SUCCESS;
        }

        // Any valid account resolves, online or not: online match, UUID literal, the offline
        // cache, and finally a Mojang lookup for players never seen on this server.
        CommandPlayers.withTarget(plugin, sender, targetArg.orElseThrow(), MessageKeys.COMMON_PLAYER_LOOKUP_FAILED,
                target -> openRecord(plugin, sender, kind, target.uniqueIdentifier(), target.name()));
        return Command.SINGLE_SUCCESS;
    }

    private static void openRecord(
            @NotNull RecordHost plugin,
            @NotNull CommandSender sender,
            @NotNull Kind kind,
            @NotNull UUID targetUniqueId,
            @NotNull String targetName) {
        if (sender instanceof Player player && PlayerFileMenu.opensFileOf(player, targetUniqueId)) {
            PlayerFileMenu.open(player, plugin, targetUniqueId, targetName, MenuNavigator.Placement.ROOT);
            return;
        }

        // A player gets the record as a screen, with the engine's loading screen while it loads and a
        // failure shown on the screen. The console reads it as lines in chat.
        if (sender instanceof Player player) {
            if (kind == Kind.POLICE) {
                PoliceRecordMenu.open(player, plugin, targetUniqueId, targetName, MenuNavigator.Placement.ROOT);
            } else {
                CriminalRecordMenu.open(player, plugin, targetUniqueId, targetName, MenuNavigator.Placement.ROOT);
            }
            return;
        }

        if (kind == Kind.POLICE) {
            showPoliceRecord(plugin, sender, targetUniqueId, targetName);
        } else {
            showCriminalRecord(plugin, sender, targetUniqueId, targetName);
        }
    }

    private static void showPoliceRecord(@NotNull RecordHost plugin, @NotNull CommandSender sender, @NotNull UUID uniqueId, @NotNull String playerName) {
        plugin.playerRecordManager().getOrCreatePoliceRecord(uniqueId)
                .thenAccept(policeRecord -> Bukkit.getScheduler().runTask(plugin.plugin(), () -> {
                    // The account id used to be listed here. The header already names the officer,
                    // which is the identity a reader needs, and a raw UUID is what ab8705b took off
                    // screen.
                    Messages.send(sender, MessageKeys.RECORD_POLICE_HEADER, Messages.value("player", playerName));
                    Messages.send(sender, MessageKeys.RECORD_CREATED,
                            Messages.value("created", DisplayValues.dateTime(policeRecord.createdAtEpochMs())));
                    Messages.send(sender, MessageKeys.RECORD_COMPLETED_INVESTIGATIONS,
                            Messages.value("count", String.valueOf(policeRecord.completedInvestigations().size())));
                }))
                .exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin.plugin(), () ->
                            Messages.send(sender, MessageKeys.RECORD_POLICE_LOAD_FAILED, Messages.value("error", Failures.messageOf(ex))));
                    return null;
                });
    }

    private static void showCriminalRecord(
            @NotNull RecordHost plugin,
            @NotNull CommandSender sender,
            @NotNull UUID uniqueId,
            @NotNull String playerName) {
        plugin.playerRecordManager().getOrCreateCriminalRecord(uniqueId)
                .thenAccept(criminalRecord -> Bukkit.getScheduler().runTask(plugin.plugin(), () -> {
                    Messages.send(sender, MessageKeys.RECORD_CRIMINAL_HEADER, Messages.value("player", playerName));
                    Messages.send(sender, MessageKeys.RECORD_CREATED,
                            Messages.value("created", DisplayValues.dateTime(criminalRecord.createdAtEpochMs())));
                    Messages.send(sender, MessageKeys.RECORD_WANTED_LEVEL,
                            Messages.value("level", String.valueOf(criminalRecord.wantedLevel())));
                    Messages.send(sender, MessageKeys.RECORD_INVOLVED_INVESTIGATIONS,
                            Messages.value("count", String.valueOf(criminalRecord.involvedInvestigations().size())));
                }))
                .exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin.plugin(), () ->
                            Messages.send(sender, MessageKeys.RECORD_CRIMINAL_LOAD_FAILED, Messages.value("error", Failures.messageOf(ex))));
                    return null;
                });
    }
}
