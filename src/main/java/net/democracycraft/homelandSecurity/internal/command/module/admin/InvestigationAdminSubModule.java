package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Admin sub-module for managing investigations.
 * <p>
 * Commands:
 * <ul>
 *   <li>/hs admin investigation progress &lt;title&gt; &lt;player&gt; &lt;add|remove|set&gt; &lt;amount&gt;</li>
 *   <li>/hs admin investigation detective &lt;title&gt; &lt;add|remove&gt; &lt;player&gt;</li>
 * </ul>
 */
public class InvestigationAdminSubModule implements SubModule {


    private final HomelandSecurity plugin;

    public InvestigationAdminSubModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "investigation";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Manage investigation detectives, progress, status and deletion");
    }

    @Override
    public int getMinArgs() {
        return 1; // At least the action (progress/detective)
    }

    @Override
    public @NotNull String getPermission() {
        return HomelandSecurityPermission.ADMIN_TOOLS.getPermission();
    }

    private @NotNull InvestigationManager getInvestigationManager() {
        return plugin.getInvestigationManager();
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!plugin.isInvestigationManagerReady()) return List.of();

        return switch (args.length) {
            case 1 -> Stream.of("progress", "detective", "status", "delete")
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
            case 2 -> getInvestigationTitleCompletions(args[1]);
            case 3 -> getThirdArgCompletions(args[0], args[2]);
            case 4 -> getFourthArgCompletions(args[0], args[3]);
            default -> List.of();
        };
    }

    private @NotNull @Unmodifiable List<String> getInvestigationTitleCompletions(String partial) {
        return getInvestigationManager().getInvestigations().stream()
                .map(inv -> PlainTextComponentSerializer.plainText().serialize(inv.getTitle()))
                .filter(title -> title.toLowerCase().startsWith(partial.toLowerCase()))
                .map(this::escapeTitle)
                .toList();
    }

    private List<String> getThirdArgCompletions(@NotNull String action, String partial) {
        if (action.equalsIgnoreCase("progress")) {
            // Player name completion
            return getOnlinePlayerNames(partial);
        } else if (action.equalsIgnoreCase("detective")) {
            return Stream.of("add", "remove")
                    .filter(s -> s.startsWith(partial.toLowerCase()))
                    .toList();
        } else if (action.equalsIgnoreCase("status")) {
            return Arrays.stream(InvestigationStatus.values())
                    .map(Enum::name)
                    .filter(s -> s.toLowerCase().startsWith(partial.toLowerCase()))
                    .toList();
        } else if (action.equalsIgnoreCase("delete")) {
            return Stream.of("confirm")
                    .filter(s -> s.startsWith(partial.toLowerCase()))
                    .toList();
        }
        return List.of();
    }

    private List<String> getFourthArgCompletions(@NotNull String action, String partial) {
        if (action.equalsIgnoreCase("progress")) {
            return Stream.of("add", "remove", "set")
                    .filter(s -> s.startsWith(partial.toLowerCase()))
                    .toList();
        } else if (action.equalsIgnoreCase("detective")) {
            // Player name completion
            return getOnlinePlayerNames(partial);
        }
        return List.of();
    }

    private @NotNull @Unmodifiable List<String> getOnlinePlayerNames(String partial) {
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase().startsWith(partial.toLowerCase()))
                .toList();
    }

    @Contract(pure = true)
    private String escapeTitle(@NotNull String title) {
        return title.contains(" ") ? "\"" + title + "\"" : title;
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!plugin.isInvestigationManagerReady()) {
            sender.sendMessage(Component.text("Investigations are still loading. Please wait...", NamedTextColor.YELLOW));
            return false;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return false;
        }

        String action = args[0].toLowerCase();
        return switch (action) {
            case "progress" -> handleProgress(sender, Arrays.copyOfRange(args, 1, args.length));
            case "detective" -> handleDetective(sender, Arrays.copyOfRange(args, 1, args.length));
            case "status" -> handleStatus(sender, Arrays.copyOfRange(args, 1, args.length));
            case "delete" -> handleDelete(sender, Arrays.copyOfRange(args, 1, args.length));
            default -> {
                sender.sendMessage(Component.text("Unknown action: " + action, NamedTextColor.RED));
                sendUsage(sender);
                yield false;
            }
        };
    }

    private boolean handleStatus(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation status <title|uuid> <status>", NamedTextColor.RED));
            return false;
        }

        // Permission check specific to status management
        if (!HomelandSecurityPermission.INVESTIGATION_STATUS.has(sender)) {
            sender.sendMessage(Component.text("You do not have permission to change investigation status.", NamedTextColor.RED));
            return false;
        }

        String title = parseTitle(args, 0);
        int titleEndIndex = getTitleEndIndex(args, 0);
        if (args.length < titleEndIndex + 2) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation status <title|uuid> <status>", NamedTextColor.RED));
            return false;
        }

        String statusArg = args[titleEndIndex + 1];
        Investigation<?, ?> investigation = findInvestigation(title);
        if (investigation == null) {
            sender.sendMessage(Component.text("Investigation not found: " + title, NamedTextColor.RED));
            return false;
        }

        try {
            var newStatus = InvestigationStatus.valueOf(statusArg.toUpperCase());
            investigation.setStatus(newStatus);
            getInvestigationManager().saveInDatabase(investigation);
            sender.sendMessage(Component.text("Investigation status updated to " + newStatus.name(), NamedTextColor.GREEN));
            // Cleanup progress sessions if closed/cold
            if (newStatus == InvestigationStatus.SOLVED || newStatus == InvestigationStatus.COLD) {
                HomelandSecurity.getInstance().getInvestigationProgressManager().deleteAllProgressForInvestigation(investigation.getUniqueIdentifier());
            }
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(Component.text("Invalid status: " + statusArg + ". Allowed: OPEN, SOLVED, REPORTED, NOT_REPORTED, COLD", NamedTextColor.RED));
            return false;
        }

        return true;
    }

    // Delete Command
    // /hs admin investigation delete <title> confirm

    /**
     * Deletes an investigation outright: every trace in the world (minigame, scene, borders,
     * displays, brushable blocks, corpse NPC), every runtime index, and every database row (the
     * base row's foreign keys cascade over the subtype, fights, attacks, clues and detectives).
     * Irreversible, hence the mandatory trailing confirm.
     */
    private boolean handleDelete(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation delete <title|uuid> confirm", NamedTextColor.RED));
            return false;
        }

        String title = parseTitle(args, 0);
        int titleEndIndex = getTitleEndIndex(args, 0);

        Investigation<?, ?> investigation = findInvestigation(title);
        if (investigation == null) {
            sender.sendMessage(Component.text("Investigation not found: " + title, NamedTextColor.RED));
            return false;
        }

        if (args.length < titleEndIndex + 2 || !args[titleEndIndex + 1].equalsIgnoreCase("confirm")) {
            sender.sendMessage(Component.text()
                    .append(Component.text("This permanently deletes ", NamedTextColor.YELLOW))
                    .append(investigation.getTitle())
                    .append(Component.text(" (" + investigation.getStatus().name() + ", "
                            + investigation.getDetectives().size() + " detective(s), "
                            + investigation.getClues().size() + " clue(s))", NamedTextColor.GRAY))
                    .append(Component.text(" - scene, clues, corpse, history, everything.", NamedTextColor.YELLOW))
                    .build());
            sender.sendMessage(Component.text("Run again with confirm at the end to proceed.", NamedTextColor.RED));
            return false;
        }

        deleteInvestigation(sender, investigation);
        return true;
    }

    private void deleteInvestigation(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        UUID investigationId = investigation.getUniqueIdentifier();

        getInvestigationManager().removeInvestigation(investigation);

        for (var minigame : plugin.getMinigameManager().getAllMinigames()) {
            if (minigame instanceof MurderClueCaptureMinigame clueMinigame
                    && clueMinigame.getInvestigation().getUniqueIdentifier().equals(investigationId)) {
                clueMinigame.cancel();
            }
        }

        // Scene teardown: borders and clue displays hidden, brushables disposed (world blocks
        // restored, item displays and animators removed), scene dropped from every index.
        plugin.getCrimeSceneManager().deactivateScene(investigationId);

        // The corpse NPC: despawned for everyone and removed from the NPC registry, so a later
        // chunk load cannot resurrect it.
        if (investigation instanceof MurderInvestigation murderInvestigation) {
            try {
                murderInvestigation.getCorpse().destroy();
            } catch (Exception corpseGone) {
                // A corpse that never spawned or already died must not block the deletion.
            }
        }

        // Emergency reports and progress sessions of the case.
        plugin.getEmergencyManager().removeReportsByInvestigation(investigationId)
                .exceptionally(ex -> logDeleteFailure("emergency reports", investigationId, ex));
        plugin.getInvestigationProgressManager().deleteAllProgressForInvestigation(investigationId)
                .exceptionally(ex -> logDeleteFailure("progress sessions", investigationId, ex));

        // Database: deleting the base row cascades over murder subtype, fights, attacks, item and
        // corpse clues, and detective assignments via their foreign keys.
        plugin.getDatabaseBootstrap().getInvestigationDaoRepository()
                .loadAsync(investigationId)
                .thenCompose(row -> row
                        .map(dao -> plugin.getDatabaseBootstrap().getInvestigationDaoRepository().deleteAsync(dao))
                        .orElseGet(() -> CompletableFuture.completedFuture(null)))
                .thenRun(() -> {
                    sender.sendMessage(Component.text(
                            "Investigation deleted - world cleaned and database rows removed.", NamedTextColor.GREEN));

                    // Second pass: a save chain already past the tombstone check when the delete
                    // ran can have re-inserted the base row in between. One delayed re-delete
                    // sweeps any such zombie; finding nothing is the normal case.
                    plugin.getServer().getScheduler().runTaskLater(plugin, () ->
                            plugin.getDatabaseBootstrap().getInvestigationDaoRepository()
                                    .loadAsync(investigationId)
                                    .thenCompose(zombie -> zombie
                                            .map(dao -> plugin.getDatabaseBootstrap().getInvestigationDaoRepository().deleteAsync(dao))
                                            .orElseGet(() -> CompletableFuture.completedFuture(null)))
                                    .whenComplete((ignored, ex) -> {
                                        if (ex != null) {
                                            logDeleteFailure("zombie sweep", investigationId, ex);
                                        }
                                    }), 100L);
                })
                .exceptionally(ex -> {
                    logDeleteFailure("database rows", investigationId, ex);
                    sender.sendMessage(Component.text(
                            "Investigation removed from the world, but deleting its database rows failed: "
                                    + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
    }

    private @Nullable Void logDeleteFailure(@NotNull String what, @NotNull UUID investigationId, @NotNull Throwable throwable) {
        plugin.getComponentLogger().warn(Component.text(
                "Failed to delete " + what + " of investigation " + investigationId + ": " + throwable.getMessage(),
                NamedTextColor.RED));
        return null;
    }

    // Progress Command
    // /hs admin investigation progress <title> <player> <add|remove|set> <amount>

    private boolean handleProgress(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 4) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation progress <title> <player> <add|remove|set> <amount>", NamedTextColor.RED));
            return false;
        }

        String title = parseTitle(args, 0);
        int titleEndIndex = getTitleEndIndex(args, 0);

        if (args.length < titleEndIndex + 4) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation progress <title> <player> <add|remove|set> <amount>", NamedTextColor.RED));
            return false;
        }

        String playerArg = args[titleEndIndex + 1];
        String operation = args[titleEndIndex + 2];
        String amountStr = args[titleEndIndex + 3];

        Investigation<?, ?> investigation = findInvestigation(title);
        if (investigation == null) {
            sender.sendMessage(Component.text("Investigation not found: " + title, NamedTextColor.RED));
            return false;
        }

        int amount;
        try {
            amount = Integer.parseInt(amountStr);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Invalid amount: " + amountStr, NamedTextColor.RED));
            return false;
        }

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                sender.sendMessage(Component.text("Player not found: " + playerArg, NamedTextColor.RED));
                return;
            }

            if (!investigation.isDetective(uuid)) {
                sender.sendMessage(Component.text("Player is not a detective on this investigation.", NamedTextColor.RED));
                return;
            }

            int currentProgress = investigation.getDetectiveProgress(uuid);
            int newProgress = switch (operation.toLowerCase()) {
                case "add" -> currentProgress + amount;
                case "remove" -> Math.max(0, currentProgress - amount);
                case "set" -> amount;
                default -> {
                    sender.sendMessage(Component.text("Invalid operation: " + operation + ". Use add, remove, or set.", NamedTextColor.RED));
                    yield -1;
                }
            };

            if (newProgress < 0) return;

            investigation.setDetectiveProgress(uuid, newProgress);
            getInvestigationManager().saveInDatabase(investigation);

            sender.sendMessage(Component.text("Progress updated: " + currentProgress + " -> " + newProgress, NamedTextColor.GREEN));
        });

        return true;
    }

    // Detective Command
    // /hs admin investigation detective <title> <add|remove> <player>

    private boolean handleDetective(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation detective <title> <add|remove> <player>", NamedTextColor.RED));
            return false;
        }

        String title = parseTitle(args, 0);
        int titleEndIndex = getTitleEndIndex(args, 0);

        if (args.length < titleEndIndex + 3) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation detective <title> <add|remove> <player>", NamedTextColor.RED));
            return false;
        }

        String operation = args[titleEndIndex + 1];
        String playerArg = args[titleEndIndex + 2];

        Investigation<?, ?> investigation = findInvestigation(title);
        if (investigation == null) {
            sender.sendMessage(Component.text("Investigation not found: " + title, NamedTextColor.RED));
            return false;
        }

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                sender.sendMessage(Component.text("Player not found: " + playerArg, NamedTextColor.RED));
                return;
            }

            switch (operation.toLowerCase()) {
                case "add" -> {
                    if (investigation.isDetective(uuid)) {
                        sender.sendMessage(Component.text("Player is already a detective on this investigation.", NamedTextColor.YELLOW));
                        return;
                    }
                    PoliceRole detective = new DetectiveRoleImp(uuid, 0);
                    investigation.assignDetective(detective);
                    getInvestigationManager().saveInDatabase(investigation);
                    plugin.getDetectiveNotificationService().notifyAssignedByAdmin(uuid, investigation);
                    sender.sendMessage(Component.text("Detective added to investigation.", NamedTextColor.GREEN));
                }
                case "remove" -> {
                    if (!investigation.isDetective(uuid)) {
                        sender.sendMessage(Component.text("Player is not a detective on this investigation.", NamedTextColor.YELLOW));
                        return;
                    }
                    investigation.removeDetective(uuid);
                    getInvestigationManager().saveInDatabase(investigation);
                    plugin.getDetectiveNotificationService().notifyUnassignedByAdmin(uuid, investigation);
                    sender.sendMessage(Component.text("Detective removed from investigation.", NamedTextColor.GREEN));

                    // An open case with nobody left on it is orphaned: only REPORTED is claimable,
                    // its emergency report was withdrawn when it was claimed, and the list shows it
                    // to no one. Removing the last detective releases it back to REPORTED, which
                    // re-issues the report so another detective can pick it up.
                    if (investigation.getDetectives().isEmpty()
                            && investigation.getStatus() == InvestigationStatus.OPEN) {
                        plugin.getServer().getScheduler().runTask(plugin, () ->
                                plugin.getInvestigationLifecycleService()
                                        .releaseToReported(investigation, "last detective removed by an admin")
                                        .exceptionally(throwable -> {
                                            plugin.getComponentLogger().warn(Component.text(
                                                    "Failed to release orphaned investigation " + investigation.getUniqueIdentifier()
                                                            + " back to REPORTED: " + throwable.getMessage(), NamedTextColor.RED));
                                            return null;
                                        }));
                        sender.sendMessage(Component.text("No detectives remain; the investigation was released back to REPORTED and its report re-issued.", NamedTextColor.YELLOW));
                    }
                }
                default -> sender.sendMessage(Component.text("Invalid operation: " + operation + ". Use add or remove.", NamedTextColor.RED));
            }
        });

        return true;
    }

    // Helper Methods

    private @Nullable Investigation<?, ?> findInvestigation(@NotNull String title) {
        String trimmed = title.trim();
        // Try as UUID first
        try {
            UUID id = UUID.fromString(trimmed);
            return getInvestigationManager().getInvestigation(id);
        } catch (IllegalArgumentException ignored) {
            // Not a UUID - fall through to title search
        }

        // An exact title always wins: with Murder of Player and Murder of Player #2 both live, the
        // shorter title is contained in the longer one, and a single contains-pass would resolve
        // to whichever iterates first. Fuzzy matching only decides when it is unambiguous.
        String searchTitle = trimmed.toLowerCase();
        List<Investigation<?, ?>> fuzzyMatches = new ArrayList<>();
        for (Investigation<?, ?> investigation : getInvestigationManager().getInvestigations()) {
            String investigationTitle = PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());
            if (investigationTitle.equalsIgnoreCase(trimmed)) {
                return investigation;
            }
            if (investigationTitle.toLowerCase().contains(searchTitle)) {
                fuzzyMatches.add(investigation);
            }
        }
        return fuzzyMatches.size() == 1 ? fuzzyMatches.getFirst() : null;
    }

    private @NotNull CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        return PlayerTargetResolver.resolve(plugin, playerArg)
                .thenApply(target -> target != null ? target.uniqueIdentifier() : null);
    }

    /**
     * Parses a title that may be quoted or unquoted.
     */
    private @NotNull String parseTitle(String @NotNull [] args, int startIndex) {
        if (startIndex >= args.length) return "";

        String first = args[startIndex];
        if (first.startsWith("\"")) {
            StringBuilder sb = new StringBuilder();
            for (int i = startIndex; i < args.length; i++) {
                if (!sb.isEmpty()) sb.append(" ");
                sb.append(args[i]);
                if (args[i].endsWith("\"")) break;
            }
            String result = sb.toString();
            // Remove surrounding quotes
            if (result.startsWith("\"") && result.endsWith("\"") && result.length() > 2) {
                return result.substring(1, result.length() - 1);
            }
            return result;
        }
        return first;
    }

    /**
     * Gets the index of the last argument that is part of the title.
     */
    private int getTitleEndIndex(String @NotNull [] args, int startIndex) {
        if (startIndex >= args.length) return startIndex;

        String first = args[startIndex];
        if (first.startsWith("\"")) {
            for (int i = startIndex; i < args.length; i++) {
                if (args[i].endsWith("\"")) return i;
            }
        }
        return startIndex;
    }

    private void sendUsage(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("--Investigation Admin Commands--", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/hs admin investigation progress <title> <player> <add|remove|set> <amount>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin investigation detective <title> <add|remove> <player>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin investigation status <title> <status>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin investigation delete <title> confirm", NamedTextColor.YELLOW));
    }
}
