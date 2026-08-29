package net.democracycraft.homelandSecurity.internal.command.module;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.CriminalRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.LoadingRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PoliceRecordMenu;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Stream;

public class RecordCommandModule implements CommandModule {

    private final HomelandSecurity plugin;

    public RecordCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    private @NotNull PlayerRecordManager getRecordManager() {
        return plugin.getPlayerRecordManager();
    }

    @Override
    public @NotNull String getName() {
        return "record";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Views police and criminal records");
    }

    @Override
    public int getMinArgs() {
        return 1; // At least "police" or "criminal"
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return Stream.of("police", "criminal")
                    .filter(s -> s.startsWith(partial))
                    .toList();
        }
        if (args.length == 2) {
            // Other players' names are only suggested to senders who may view others' records.
            boolean canViewOthers = sender.hasPermission(HomelandSecurityPermission.RECORD_POLICE_OTHER.getPermission())
                    || sender.hasPermission(HomelandSecurityPermission.RECORD_CRIMINAL_OTHER.getPermission());
            if (!canViewOthers) {
                return List.of();
            }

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
                ? (isOther ? HomelandSecurityPermission.RECORD_POLICE_OTHER.getPermission() : HomelandSecurityPermission.RECORD_POLICE_SELF.getPermission())
                : (isOther ? HomelandSecurityPermission.RECORD_CRIMINAL_OTHER.getPermission() : HomelandSecurityPermission.RECORD_CRIMINAL_SELF.getPermission());

        if (!sender.hasPermission(requiredPermission)) {
            sender.sendMessage(Component.text("You don't have permission to view this record.", NamedTextColor.RED));
            return false;
        }

        // Self: no resolution needed.
        if (targetArg == null) {
            Player self = (Player) sender;
            openRecord(sender, isPolice, self.getUniqueId(), self.getName());
            return true;
        }

        // Any valid account resolves, online or not: online match, UUID literal, the offline
        // cache, and finally a Mojang lookup for players never seen on this server.
        PlayerTargetResolver.resolve(plugin, targetArg)
                .thenAccept(target -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (target == null) {
                        sender.sendMessage(Component.text("Player not found: " + targetArg, NamedTextColor.RED));
                        return;
                    }
                    openRecord(sender, isPolice, target.uniqueIdentifier(), target.name());
                }))
                .exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin, () ->
                            sender.sendMessage(Component.text("Failed to resolve player: " + ex.getMessage(), NamedTextColor.RED)));
                    return null;
                });
        return true;
    }

    private void openRecord(@NotNull CommandSender sender, boolean isPolice, @NotNull UUID targetUUID, @NotNull String targetName) {
        // Show loading dialog for players
        if (sender instanceof Player player) {
            LoadingRecordMenu loadingMenu = new LoadingRecordMenu();
            Dialog loadingDialog = DialogFactory.create(loadingMenu);
            if (loadingDialog != null) {
                player.showDialog(loadingDialog);
            }
        }

        if (isPolice) {
            showPoliceRecord(sender, targetUUID, targetName);
        } else {
            showCriminalRecord(sender, targetUUID, targetName);
        }
    }

    private void showPoliceRecord(@NotNull CommandSender sender, @NotNull UUID uuid, @NotNull String playerName) {
        getRecordManager().getOrCreatePoliceRecord(uuid).thenAccept(policeRecord -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (sender instanceof Player player) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("%player_name%", playerName);
                placeholders.put("%created_at%", formatTimestamp(policeRecord.getCreatedAtEpochMs()));
                placeholders.put("%completed_count%", String.valueOf(policeRecord.getCompletedInvestigations().size()));

                PoliceRecordMenuConfig config = new PoliceRecordMenuConfig(
                        plugin.getPoliceRecordMenuConfig(),
                        placeholders
                );

                PoliceRecordMenu menu = new PoliceRecordMenu(policeRecord, config, playerName, plugin);
                Dialog dialog = DialogFactory.create(menu);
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
        })).exceptionally(ex -> {
            // Without this the player is left staring at the loading dialog with no feedback.
            Bukkit.getScheduler().runTask(plugin, () ->
                    sender.sendMessage(Component.text("Failed to load the police record: " + ex.getMessage(), NamedTextColor.RED)));
            return null;
        });
    }

    private void showCriminalRecord(@NotNull CommandSender sender, @NotNull UUID uuid, @NotNull String playerName) {
        getRecordManager().getOrCreateCriminalRecord(uuid).thenAccept(criminalRecord -> Bukkit.getScheduler().runTask(plugin, () -> {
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

                CriminalRecordMenu menu = new CriminalRecordMenu(criminalRecord, config, playerName, plugin);
                Dialog dialog = DialogFactory.create(menu);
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
        })).exceptionally(ex -> {
            // Without this the player is left staring at the loading dialog with no feedback.
            Bukkit.getScheduler().runTask(plugin, () ->
                    sender.sendMessage(Component.text("Failed to load the criminal record: " + ex.getMessage(), NamedTextColor.RED)));
            return null;
        });
    }

    private String formatTimestamp(long epochMs) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(epochMs));
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(
                HomelandSecurityPermission.RECORD_POLICE_SELF.getPermission(),
                HomelandSecurityPermission.RECORD_CRIMINAL_SELF.getPermission(),
                HomelandSecurityPermission.RECORD_POLICE_OTHER.getPermission(),
                HomelandSecurityPermission.RECORD_CRIMINAL_OTHER.getPermission()
        );
    }
}
