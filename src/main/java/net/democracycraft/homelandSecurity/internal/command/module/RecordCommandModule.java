package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.CriminalRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.LoadingRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PoliceRecordMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class RecordCommandModule implements CommandModule {

    private static final String PERMISSION_POLICE_SELF = "homelandsecurity.record.police.self";
    private static final String PERMISSION_CRIMINAL_SELF = "homelandsecurity.record.criminal.self";
    private static final String PERMISSION_POLICE_OTHER = "homelandsecurity.record.police.other";
    private static final String PERMISSION_CRIMINAL_OTHER = "homelandsecurity.record.criminal.other";

    private final HomelandSecurity plugin;

    public RecordCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    private PlayerRecordManager getRecordManager() {
        return plugin.getPlayerRecordManager();
    }

    @Override
    public @NotNull String getName() {
        return "record";
    }

    @Override
    public int getMinArgs() {
        return 1; // At least "police" or "criminal"
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return List.of("police", "criminal").stream()
                    .filter(s -> s.startsWith(partial))
                    .toList();
        }
        if (args.length == 2) {
            String partial = args[1].toLowerCase();
            // Suggest online player names
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(partial))
                    .toList();
        }
        return List.of();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /homelandsecurity record <police|criminal> [player]", NamedTextColor.RED));
            return false;
        }

        String recordType = args[0].toLowerCase();
        if (!recordType.equals("police") && !recordType.equals("criminal")) {
            sender.sendMessage(Component.text("Invalid record type. Use 'police' or 'criminal'.", NamedTextColor.RED));
            return false;
        }

        boolean isPolice = recordType.equals("police");
        String targetArg = args.length > 1 ? args[1] : null;

        // Console must provide a target
        if (sender instanceof ConsoleCommandSender && targetArg == null) {
            sender.sendMessage(Component.text("Console must specify a player name or UUID.", NamedTextColor.RED));
            return false;
        }

        // Check permissions
        boolean isOther = targetArg != null && (!(sender instanceof Player) || !sender.getName().equalsIgnoreCase(targetArg));
        String requiredPermission = isPolice
                ? (isOther ? PERMISSION_POLICE_OTHER : PERMISSION_POLICE_SELF)
                : (isOther ? PERMISSION_CRIMINAL_OTHER : PERMISSION_CRIMINAL_SELF);

        if (!sender.hasPermission(requiredPermission)) {
            sender.sendMessage(Component.text("You don't have permission to view this record.", NamedTextColor.RED));
            return false;
        }

        // Determine target UUID
        UUID targetUUID;
        String targetName;

        if (targetArg == null) {
            // Self
            targetUUID = ((Player) sender).getUniqueId();
            targetName = ((Player) sender).getName();
        } else {
            // Try to parse as UUID first
            try {
                targetUUID = UUID.fromString(targetArg);
                // Get name from online player or use Unknown
                Player onlinePlayer = Bukkit.getPlayer(targetUUID);
                targetName = onlinePlayer != null ? onlinePlayer.getName() : targetArg;
            } catch (IllegalArgumentException e) {
                // Not a UUID, try to get by name from online players
                Player onlinePlayer = Bukkit.getPlayer(targetArg);
                if (onlinePlayer != null) {
                    targetUUID = onlinePlayer.getUniqueId();
                    targetName = onlinePlayer.getName();
                } else {
                    sender.sendMessage(Component.text("Player not found or not online: " + targetArg, NamedTextColor.RED));
                    return false;
                }
            }
        }

        // Show loading dialog for players
        if (sender instanceof Player player) {
            LoadingRecordMenu loadingMenu = new LoadingRecordMenu();
            io.papermc.paper.dialog.Dialog loadingDialog = DialogFactory.create(loadingMenu);
            if (loadingDialog != null) {
                player.showDialog(loadingDialog);
            }
        }

        final UUID finalUUID = targetUUID;
        final String finalName = targetName;

        if (isPolice) {
            showPoliceRecord(sender, finalUUID, finalName);
        } else {
            showCriminalRecord(sender, finalUUID, finalName);
        }

        return true;
    }

    private void showPoliceRecord(@NotNull CommandSender sender, @NotNull UUID uuid, @NotNull String playerName) {
        getRecordManager().getOrCreatePoliceRecord(uuid).thenAccept(policeRecord -> {
            if (sender instanceof Player player) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("%player_name%", playerName);
                placeholders.put("%created_at%", formatTimestamp(policeRecord.getCreatedAtEpochMs()));
                placeholders.put("%completed_count%", String.valueOf(policeRecord.getCompletedInvestigations().size()));

                PoliceRecordMenuConfig config = new PoliceRecordMenuConfig(
                        plugin.getPoliceRecordMenuConfig(),
                        placeholders
                );

                PoliceRecordMenu menu = new PoliceRecordMenu(policeRecord, config, playerName);
                io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
                if (dialog != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> player.showDialog(dialog));
                }
            } else {
                // Console output
                sender.sendMessage(Component.text("=== Police Record for " + playerName + " ===", NamedTextColor.GOLD));
                sender.sendMessage(Component.text("UUID: " + uuid, NamedTextColor.WHITE));
                sender.sendMessage(Component.text("Record Created: " + formatTimestamp(policeRecord.getCreatedAtEpochMs()), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Completed Investigations: " + policeRecord.getCompletedInvestigations().size(), NamedTextColor.YELLOW));
            }
        });
    }

    private void showCriminalRecord(@NotNull CommandSender sender, @NotNull UUID uuid, @NotNull String playerName) {
        getRecordManager().getOrCreateCriminalRecord(uuid).thenAccept(criminalRecord -> {
            if (sender instanceof Player player) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("%player_name%", playerName);
                placeholders.put("%created_at%", formatTimestamp(criminalRecord.getCreatedAtEpochMs()));
                placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
                placeholders.put("%involved_count%", String.valueOf(criminalRecord.getInvolvedInvestigations().size()));

                CriminalRecordMenuConfig config = new CriminalRecordMenuConfig(
                        plugin.getCriminalRecordMenuConfig(),
                        placeholders
                );

                CriminalRecordMenu menu = new CriminalRecordMenu(criminalRecord, config, playerName);
                io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
                if (dialog != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> player.showDialog(dialog));
                }
            } else {
                // Console output
                sender.sendMessage(Component.text("=== Criminal Record for " + playerName + " ===", NamedTextColor.RED));
                sender.sendMessage(Component.text("UUID: " + uuid, NamedTextColor.WHITE));
                sender.sendMessage(Component.text("Record Created: " + formatTimestamp(criminalRecord.getCreatedAtEpochMs()), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Wanted Level: " + criminalRecord.getWantedLevel(), NamedTextColor.YELLOW));
                sender.sendMessage(Component.text("Involved Investigations: " + criminalRecord.getInvolvedInvestigations().size(), NamedTextColor.YELLOW));
            }
        });
    }

    private String formatTimestamp(long epochMs) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(epochMs));
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(PERMISSION_POLICE_SELF, PERMISSION_CRIMINAL_SELF, PERMISSION_POLICE_OTHER, PERMISSION_CRIMINAL_OTHER);
    }
}
