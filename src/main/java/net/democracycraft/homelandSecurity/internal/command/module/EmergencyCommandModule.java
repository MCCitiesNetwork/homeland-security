package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.target.CorpseTargetResolver;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency.EmergencyReportsMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Command module for /homelandsecurity emergency
 * <p>
 *
 */
public class EmergencyCommandModule implements CommandModule {

    private final EmergencyManager emergencyManager;
    private final HomelandSecurity plugin;

    /**
     * Built lazily: constructing it eagerly would let a missing or invalid emergency-targeting
     * config throw during module loading and take every command module down with it.
     */
    private CorpseTargetResolver corpseTargetResolver;

    public EmergencyCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.emergencyManager = plugin.getEmergencyManager();
    }

    private @Nullable CorpseTargetResolver resolver(@NotNull org.bukkit.entity.Player player) {
        if (corpseTargetResolver == null) {
            try {
                corpseTargetResolver = new CorpseTargetResolver(plugin);
            } catch (IllegalStateException | IllegalArgumentException notReady) {
                player.sendMessage(Component.text(
                        "Emergency targeting is not available: " + notReady.getMessage(), NamedTextColor.RED));
                return null;
            }
        }
        return corpseTargetResolver;
    }

    @Override
    public @NotNull String getName() {
        return "emergency";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Files and reviews emergency reports");
    }

    @Override
    public int getMinArgs() {
        return 1; // e.g. subcommands like "list", "view <id>", or direct submit
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length == 1) {
            return List.of(
                    "submit",
                    "list",
                    "view",
                    "menu",
                    "open"
            );
        }
        return List.of();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        String sub = args[0].toLowerCase();
        if (sub.equals("submit")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(
                        Component.text(
                                "Only players can submit emergency reports.",
                                NamedTextColor.RED)
                );
                return false;
            }
            if (args.length > 1) {
                player.sendMessage(
                        Component.text(
                                "Usage: /homelandsecurity emergency submit)", NamedTextColor.RED));
                return false;
            }
            CorpseTargetResolver targetResolver = resolver(player);
            if (targetResolver == null) {
                return false;
            }
            targetResolver.resolve(player).ifPresentOrElse(investigation -> {
                CompletableFuture<EmergencyReportDto> fut = emergencyManager
                        .submitReport(
                                investigation.getUniqueIdentifier(),
                                player.getUniqueId()
                        );
                fut.thenAccept(dto -> {
                            if (dto == null) return;

                            player.sendMessage(
                                    Component.text(
                                            "Emergency submitted for targeted corpse: " + dto.id(),
                                            NamedTextColor.GREEN)
                            );
                }
                ).exceptionally(ex -> {
                    player.sendMessage(Component.text("Failed to submit the emergency: " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
            }, () -> player.sendMessage(Component.text("No corpse targeted. Look at the corpse.", NamedTextColor.RED)));
            return true;
        } else if (sub.equals("list")) {
            // Only allow players with view permission
            if (!HomelandSecurityPermission.DETECTIVE.has(sender))
            {
                sender.sendMessage(
                        Component.text("You don't have permission to view emergencies.",
                                NamedTextColor.RED)
                );
                return false;
            }
            emergencyManager
                    .getAllReports()
                    .thenAccept(list -> {
                sender.sendMessage(
                        Component.text("-- Emergency reports: " + list.size(),
                                NamedTextColor.GOLD)
                );
                for (EmergencyReportDto dto : list) {
                    sender.sendMessage(
                            Component.text(
                                    dto.id() + " -> inv:" +
                                            dto.investigationId() +
                                            " reporter:" + dto.reporterId(),
                                    NamedTextColor.WHITE)
                    );
                }
            });
            return true;
        } else if (sub.equals("menu") || sub.equals("open")) {
            // Open the visual Emergency Reports menu for detectives/staff
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text("Only players can open the emergency reports menu.", NamedTextColor.RED));
                return false;
            }

            if (!HomelandSecurityPermission.DETECTIVE.has(sender)) {
                sender.sendMessage(Component.text("You don't have permission to view emergency reports.", NamedTextColor.RED));
                return false;
            }

            // Ensure config is loaded
            try {
                var config = plugin.getEmergencyReportsMenuConfig();
                var menu = new EmergencyReportsMenu(config, plugin);
                var dialog = DialogFactory.create(menu);
                if (dialog != null) player.showDialog(dialog);
            } catch (IllegalStateException ise) {
                sender.sendMessage(Component.text("Emergency reports menu is not available (config not loaded).", NamedTextColor.RED));
            }

            return true;
        } else if (sub.equals("view") && args.length >= 2) {
            if (!HomelandSecurityPermission.EMERGENCY_REPORT_VIEW.has(sender))
            {
                sender.sendMessage(
                        Component.text("You don't have permission to view emergencies.",
                                NamedTextColor.RED)
                );
                return false;
            }
            try {
                UUID id = UUID.fromString(args[1]);
                emergencyManager
                        .getReport(id)
                        .thenAccept(dto -> {
                    sender.sendMessage(
                            Component.text("Report " + dto.id(),
                                    NamedTextColor.GOLD)
                    );
                    sender.sendMessage(
                            Component.text("Investigation: " + dto.investigationId(),
                                    NamedTextColor.WHITE)
                    );
                    sender.sendMessage(
                            Component.text("Reporter: " + dto.reporterId(),
                                    NamedTextColor.WHITE)
                    );
                    sender.sendMessage(
                            Component.text(
                                    "Created: " + dto.createdAtEpochMs(), NamedTextColor.GRAY)
                    );
                }).exceptionally(_ -> {
                    sender.sendMessage(Component.text(
                            "Report not found: " + args[1],
                            NamedTextColor.RED)
                    );
                    return null;
                });
            } catch (IllegalArgumentException e) {
                sender.sendMessage(Component.text(
                        "Invalid UUID: " + args[1],
                        NamedTextColor.RED));
                return false;
            }
            return true;
        }

        sender.sendMessage(Component.text(
                "Unknown subcommand for emergency.",
                NamedTextColor.RED)
        );
        return false;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(
                HomelandSecurityPermission.DETECTIVE.getPermission(),
                HomelandSecurityPermission.EMERGENCY_SEND.getPermission(),
                HomelandSecurityPermission.EMERGENCY_REPORT_VIEW.getPermission()
        );
    }
}



