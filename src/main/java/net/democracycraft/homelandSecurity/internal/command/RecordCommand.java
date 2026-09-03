package net.democracycraft.homelandSecurity.internal.command;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.CriminalRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.LoadingRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PoliceRecordMenu;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * {@code /hs record police|criminal [player]} - opens a player's police or criminal record.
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

    /** A record kind and the pair of permissions that decide who may read it. */
    private enum Kind {
        POLICE("police",
                HomelandSecurityPermission.RECORD_POLICE_SELF,
                HomelandSecurityPermission.RECORD_POLICE_OTHER),
        CRIMINAL("criminal",
                HomelandSecurityPermission.RECORD_CRIMINAL_SELF,
                HomelandSecurityPermission.RECORD_CRIMINAL_OTHER);

        private final @NotNull String literal;
        private final @NotNull HomelandSecurityPermission self;
        private final @NotNull HomelandSecurityPermission other;

        Kind(@NotNull String literal,
             @NotNull HomelandSecurityPermission self,
             @NotNull HomelandSecurityPermission other) {
            this.literal = literal;
            this.self = self;
            this.other = other;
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
                .optional(TARGET, StringParser.stringParser(), targetSuggestions(kind))
                .commandDescription(Description.of("Views a " + kind.literal + " record"))
                // Which of the two permissions applies depends on whose record was asked for, and
                // that is only known once the optional argument has parsed - so the node carries
                // the any-of gate the old module declared, and the handler makes the exact call.
                .permission(Permission.anyOf(
                        Permission.permission(kind.self.getPermission()),
                        Permission.permission(kind.other.getPermission())))
                .handler(context -> execute(context, kind))
                .build();
    }

    /**
     * Online names, but only for senders who may read someone else's record: a completion list is
     * a disclosure like any other.
     */
    private @NotNull SuggestionProvider<Source> targetSuggestions(@NotNull Kind kind) {
        return SuggestionProvider.blockingStrings((context, input) -> {
            if (!kind.other.has(context.sender().source())) {
                return List.of();
            }

            String prefix = input.peekString().toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        });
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
        if (!(isOther ? kind.other : kind.self).has(sender)) {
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
        PlayerTargetResolver.resolve(plugin, targetArg)
                .thenAccept(target -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (target == null) {
                        Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", targetArg));
                        return;
                    }
                    openRecord(sender, kind, target.uniqueIdentifier(), target.name());
                }))
                .exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED, Messages.value("error", ex.getMessage())));
                    return null;
                });
    }

    private void openRecord(@NotNull CommandSender sender, @NotNull Kind kind, @NotNull UUID targetUniqueId, @NotNull String targetName) {
        // The record load is a round-trip to the database, so a player gets something on screen
        // while it runs.
        if (sender instanceof Player player) {
            Dialog loadingDialog = DialogFactory.create(new LoadingRecordMenu());
            if (loadingDialog != null) {
                player.showDialog(loadingDialog);
            }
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
                    if (sender instanceof Player player) {
                        Map<String, String> placeholders = new HashMap<>();
                        placeholders.put("%player_name%", playerName);
                        placeholders.put("%created_at%", formatTimestamp(policeRecord.getCreatedAtEpochMs()));
                        placeholders.put("%completed_count%", String.valueOf(policeRecord.getCompletedInvestigations().size()));

                        PoliceRecordMenuConfig config = new PoliceRecordMenuConfig(
                                plugin.getPoliceRecordMenuConfig(), placeholders);

                        Dialog dialog = DialogFactory.create(
                                new PoliceRecordMenu(policeRecord, config, playerName, plugin));
                        if (dialog != null) {
                            player.showDialog(dialog);
                        }
                        return;
                    }

                    // The account id used to be listed here. The header already names the officer,
                    // which is the identity a reader needs, and a raw UUID is what ab8705b took off
                    // screen.
                    Messages.send(sender, MessageKeys.RECORD_POLICE_HEADER, Messages.value("player", playerName));
                    Messages.send(sender, MessageKeys.RECORD_CREATED,
                            Messages.value("created", formatTimestamp(policeRecord.getCreatedAtEpochMs())));
                    Messages.send(sender, MessageKeys.RECORD_COMPLETED_INVESTIGATIONS,
                            Messages.value("count", String.valueOf(policeRecord.getCompletedInvestigations().size())));
                }))
                .exceptionally(ex -> {
                    // Without this the player is left staring at the loading dialog with no feedback.
                    Bukkit.getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.RECORD_POLICE_LOAD_FAILED, Messages.value("error", ex.getMessage())));
                    return null;
                });
    }

    private void showCriminalRecord(@NotNull CommandSender sender, @NotNull UUID uniqueId, @NotNull String playerName) {
        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(uniqueId)
                .thenAccept(criminalRecord -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (sender instanceof Player player) {
                        Map<String, String> placeholders = new HashMap<>();
                        placeholders.put("%player_name%", playerName);
                        placeholders.put("%created_at%", formatTimestamp(criminalRecord.getCreatedAtEpochMs()));
                        placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
                        placeholders.put("%involved_count%", String.valueOf(criminalRecord.getInvolvedInvestigations().size()));

                        CriminalRecordMenuConfig config = new CriminalRecordMenuConfig(
                                plugin.getCriminalRecordMenuConfig(), placeholders);

                        Dialog dialog = DialogFactory.create(
                                new CriminalRecordMenu(criminalRecord, config, playerName, plugin));
                        if (dialog != null) {
                            player.showDialog(dialog);
                        }
                        return;
                    }

                    Messages.send(sender, MessageKeys.RECORD_CRIMINAL_HEADER, Messages.value("player", playerName));
                    Messages.send(sender, MessageKeys.RECORD_CREATED,
                            Messages.value("created", formatTimestamp(criminalRecord.getCreatedAtEpochMs())));
                    Messages.send(sender, MessageKeys.RECORD_WANTED_LEVEL,
                            Messages.value("level", String.valueOf(criminalRecord.getWantedLevel())));
                    Messages.send(sender, MessageKeys.RECORD_INVOLVED_INVESTIGATIONS,
                            Messages.value("count", String.valueOf(criminalRecord.getInvolvedInvestigations().size())));
                }))
                .exceptionally(ex -> {
                    // Without this the player is left staring at the loading dialog with no feedback.
                    Bukkit.getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.RECORD_CRIMINAL_LOAD_FAILED, Messages.value("error", ex.getMessage())));
                    return null;
                });
    }

    private static @NotNull String formatTimestamp(long epochMs) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(epochMs));
    }
}
