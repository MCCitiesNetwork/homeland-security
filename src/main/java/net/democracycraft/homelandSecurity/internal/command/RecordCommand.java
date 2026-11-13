package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.CriminalRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PoliceRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.permission.SelfOrOther;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * {@code /hs record police|criminal [player]} - opens a player's police or criminal record.
 * <p>
 * A player who may read other players' criminal records gets the player file for anybody else,
 * from either kind: it holds both records' cases. Their own record still opens as it did.
 * <p>
 * The record kind is a literal rather than an argument because the two kinds are gated by
 * different permissions, and a literal is the only place Cloud can hang a permission that
 * differs between them.
 */
public record RecordCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String TARGET = "player";

    public RecordCommand {
        Objects.requireNonNull(plugin, "plugin");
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

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        return List.of(command(builder, Kind.POLICE), command(builder, Kind.CRIMINAL));
    }

    private @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder, @NotNull Kind kind) {
        return builder
                .literal("record")
                .literal(kind.literal)
                // A name, not an online player: the resolver behind it accepts UUIDs and accounts
                // that have never joined this server, which no Bukkit player parser would match.
                // Names are offered only to senders who may read somebody else's record.
                .optional(TARGET, StringParser.stringParser(), CommandPlayers.onlineNamesFor(kind.read.other()))
                .commandDescription(Description.of("Views a " + kind.literal + " record"))
                // Which of the two permissions applies depends on whose record was asked for, and
                // that is only known once the optional argument has parsed - so the node carries
                // the any-of gate the old module declared, and the handler makes the exact call.
                .permission(CommandPlayers.anyOf(kind.read.any()))
                .handler(context -> execute(context, kind))
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context, @NotNull Kind kind) {
        CommandSender sender = context.sender().source();
        String targetArg = context.<String>optional(TARGET).orElse(null);

        // "Your own record" means nothing to a sender that is not a player.
        if (targetArg == null && !(sender instanceof Player)) {
            Messages.send(sender, MessageKeys.RECORD_CONSOLE_NEEDS_PLAYER);
            return;
        }

        boolean isOther = targetArg != null
                && (!(sender instanceof Player) || !sender.getName().equalsIgnoreCase(targetArg));
        if (!kind.read.allows(sender, !isOther)) {
            Messages.send(sender, MessageKeys.RECORD_NO_PERMISSION);
            return;
        }

        if (targetArg == null) {
            Player self = (Player) sender;
            openRecord(sender, kind, self.getUniqueId(), self.getName());
            return;
        }

        // Any valid account resolves, online or not: online match, UUID literal, the offline
        // cache, and finally a Mojang lookup for players never seen on this server.
        CommandPlayers.withTarget(plugin, sender, targetArg, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED,
                target -> openRecord(sender, kind, target.uniqueIdentifier(), target.name()));
    }

    private void openRecord(@NotNull CommandSender sender, @NotNull Kind kind, @NotNull UUID targetUniqueId, @NotNull String targetName) {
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
            showPoliceRecord(sender, targetUniqueId, targetName);
        } else {
            showCriminalRecord(sender, targetUniqueId, targetName);
        }
    }

    private void showPoliceRecord(@NotNull CommandSender sender, @NotNull UUID uniqueId, @NotNull String playerName) {
        plugin.getPlayerRecordManager().getOrCreatePoliceRecord(uniqueId)
                .thenAccept(policeRecord -> Bukkit.getScheduler().runTask(plugin, () -> {
                    // The account id used to be listed here. The header already names the officer,
                    // which is the identity a reader needs, and a raw UUID is what ab8705b took off
                    // screen.
                    Messages.send(sender, MessageKeys.RECORD_POLICE_HEADER, Messages.value("player", playerName));
                    Messages.send(sender, MessageKeys.RECORD_CREATED,
                            Messages.value("created", DisplayValues.dateTime(policeRecord.getCreatedAtEpochMs())));
                    Messages.send(sender, MessageKeys.RECORD_COMPLETED_INVESTIGATIONS,
                            Messages.value("count", String.valueOf(policeRecord.getCompletedInvestigations().size())));
                }))
                .exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.RECORD_POLICE_LOAD_FAILED, Messages.value("error", Failures.messageOf(ex))));
                    return null;
                });
    }

    private void showCriminalRecord(@NotNull CommandSender sender, @NotNull UUID uniqueId, @NotNull String playerName) {
        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(uniqueId)
                .thenAccept(criminalRecord -> Bukkit.getScheduler().runTask(plugin, () -> {
                    Messages.send(sender, MessageKeys.RECORD_CRIMINAL_HEADER, Messages.value("player", playerName));
                    Messages.send(sender, MessageKeys.RECORD_CREATED,
                            Messages.value("created", DisplayValues.dateTime(criminalRecord.getCreatedAtEpochMs())));
                    Messages.send(sender, MessageKeys.RECORD_WANTED_LEVEL,
                            Messages.value("level", String.valueOf(criminalRecord.getWantedLevel())));
                    Messages.send(sender, MessageKeys.RECORD_INVOLVED_INVESTIGATIONS,
                            Messages.value("count", String.valueOf(criminalRecord.getInvolvedInvestigations().size())));
                }))
                .exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.RECORD_CRIMINAL_LOAD_FAILED, Messages.value("error", Failures.messageOf(ex))));
                    return null;
                });
    }
}
