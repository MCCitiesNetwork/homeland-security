package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.target.CorpseTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Command module for `/homelandsecurity emergency ...` (skeleton).
 * <p>
 * This module is a placeholder that demonstrates how to hook into the EmergencyManager.
 */
// TODO implement cd
public class EmergencyCommandModule implements CommandModule {

    private final EmergencyManager emergencyManager;
    private final CorpseTargetResolver corpseTargetResolver;

    public EmergencyCommandModule(@NotNull HomelandSecurity plugin) {
        this.emergencyManager = plugin.getEmergencyManager();
        this.corpseTargetResolver = new CorpseTargetResolver(plugin);
    }

    @Override
    public @NotNull String getName() {
        return "emergency";
    }

    @Override
    public int getMinArgs() {
        return 1; // e.g. subcommands like "list", "view <id>", or direct submit
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of(
                    "submit",
                    "list",
                    "view"
            );
        }
        return List.of();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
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
            corpseTargetResolver.resolve(player).ifPresentOrElse(investigation -> {
                CompletableFuture<EmergencyReportDto> fut = emergencyManager
                        .submitReport(
                                investigation.getUniqueIdentifier(),
                                player.getUniqueId()
                        );
                fut.thenAccept(dto -> player.sendMessage(
                        Component.text(
                                "Emergency submitted for targeted corpse: " + dto.id(),
                                NamedTextColor.GREEN))
                );
            }, () -> player.sendMessage(Component.text("No corpse targeted. Look at the corpse.", NamedTextColor.RED)));
            return true;
        } else if (sub.equals("list")) {
            // Only allow players with view permission
            if (!sender.hasPermission("homelandsecurity.emergency.view") &&
                    !sender.hasPermission("democracycrime.detective")
            ) {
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
        } else if (sub.equals("view") && args.length >= 2) {
            if (!sender.hasPermission("homelandsecurity.emergency.view") &&
                    !sender.hasPermission("democracycrime.detective")
            ) {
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
                }).exceptionally(t -> {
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
                "homelandsecurity.emergency.send",
                "homelandsecurity.emergency.view"
        );
    }
}



