package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * What staff can do to a case: set its status, add or remove a detective, set a detective's
 * progress, hand out its item clues, and delete it.
 * {@code /hs admin investigation} and the Case Admin screen both go through here, so the two do the
 * same thing. Every method runs on the main thread.
 */
public record CaseAdministration(@NotNull HomelandSecurity plugin) {

    /** What a detective change did. */
    public enum DetectiveChange {
        ADDED,
        ALREADY_ON_CASE,
        REMOVED,
        /** Removed the last detective of an open case, which went back to reported. */
        REMOVED_NONE_LEFT,
        NOT_ON_CASE
    }

    /**
     * A deletion under way.
     *
     * @param records what came off criminal records, or null when the eraser was not ready and the
     *                records were left as they were
     * @param rows    completes when the case's database rows are deleted
     */
    public record Deletion(@Nullable CompletableFuture<CaseRecordEraser.Outcome> records,
                           @NotNull CompletableFuture<Void> rows) {
    }

    /**
     * What a progress change did.
     *
     * @param onCase whether the player was a detective on the case; nothing changed when not
     * @param from   their progress before
     * @param to     their progress now
     */
    public record ProgressChange(boolean onCase, int from, int to) {
    }

    public CaseAdministration {
        Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Sets a detective's progress points on the case and saves it. Refuses a player who is not on
     * the case.
     *
     * @param progress the new progress, 0 or more
     */
    public @NotNull ProgressChange setProgress(@NotNull Investigation<?, ?> investigation, @NotNull UUID detective,
                                               int progress) {
        if (!investigation.isDetective(detective)) {
            return new ProgressChange(false, 0, 0);
        }
        int from = investigation.getDetectiveProgress(detective);
        investigation.setDetectiveProgress(detective, progress);
        plugin.getInvestigationManager().saveInDatabase(investigation);
        return new ProgressChange(true, from, progress);
    }

    /** The case's item clues: the clues {@link #giveItemClues} hands out. */
    public static @NotNull List<ItemClue> itemClues(@NotNull MurderInvestigation investigation) {
        return List.copyOf(investigation.getClueManager().getCluesByType(ItemClue.class));
    }

    /**
     * Puts a copy of every item clue on the case into {@code admin}'s inventory.
     *
     * @return how many were given; 0 when the case has none
     */
    public static int giveItemClues(@NotNull MurderInvestigation investigation, @NotNull Player admin) {
        int given = 0;
        for (ItemClue clue : itemClues(investigation)) {
            admin.getInventory().addItem(clue.getItem().clone());
            given++;
        }
        return given;
    }

    /**
     * Sets the case's status and saves it. A solved or cold case has no live progress left, so its
     * progress sessions are deleted.
     */
    public void setStatus(@NotNull Investigation<?, ?> investigation, @NotNull InvestigationStatus status) {
        investigation.setStatus(status);
        plugin.getInvestigationManager().saveInDatabase(investigation);
        if (status == InvestigationStatus.SOLVED || status == InvestigationStatus.COLD) {
            plugin.getInvestigationProgressManager()
                    .deleteAllProgressForInvestigation(investigation.getUniqueIdentifier());
        }
    }

    /** Puts {@code detective} on the case at no progress, and tells them. */
    public @NotNull DetectiveChange addDetective(@NotNull Investigation<?, ?> investigation, @NotNull UUID detective) {
        if (investigation.isDetective(detective)) {
            return DetectiveChange.ALREADY_ON_CASE;
        }
        investigation.assignDetective(new DetectiveRoleImp(detective, 0));
        plugin.getInvestigationManager().saveInDatabase(investigation);
        plugin.getDetectiveNotificationService().notifyAssignedByAdmin(detective, investigation);
        return DetectiveChange.ADDED;
    }

    /**
     * Takes {@code detective} off the case, and tells them. An open case with nobody left on it is
     * released back to reported, which re-issues its report so another detective can take it.
     */
    public @NotNull DetectiveChange removeDetective(@NotNull Investigation<?, ?> investigation, @NotNull UUID detective) {
        if (!investigation.isDetective(detective)) {
            return DetectiveChange.NOT_ON_CASE;
        }
        investigation.removeDetective(detective);
        plugin.getInvestigationManager().saveInDatabase(investigation);
        plugin.getDetectiveNotificationService().notifyUnassignedByAdmin(detective, investigation);

        if (!releasesWhenEmptied(investigation.getDetectives().size(), investigation.getStatus())) {
            return DetectiveChange.REMOVED;
        }
        // Released now, not on a later tick: the release sets the case back to reported before it
        // returns, so the screen that reports "none left" is rebuilt reading Reported, never Open.
        plugin.getInvestigationLifecycleService()
                .releaseToReported(investigation, "last detective removed by an admin")
                .exceptionally(throwable -> {
                    StyledLog.warn(plugin.getComponentLogger(), Component.text(
                            "Failed to release orphaned investigation " + investigation.getUniqueIdentifier()
                                    + " back to REPORTED: " + throwable.getMessage(), NamedTextColor.RED));
                    return null;
                });
        return DetectiveChange.REMOVED_NONE_LEFT;
    }

    /**
     * Whether taking a detective off leaves an orphaned case. Only an open case with nobody left on
     * it is: only a reported case can be claimed, and its report was withdrawn when it was claimed.
     *
     * @param detectivesLeft how many detectives are still on the case
     */
    public static boolean releasesWhenEmptied(int detectivesLeft, @NotNull InvestigationStatus status) {
        return detectivesLeft == 0 && status == InvestigationStatus.OPEN;
    }

    /**
     * Deletes the case outright: its charges and jailings on criminal records, everything it put in
     * the world, every runtime index and every database row. It cannot be undone.
     */
    public @NotNull Deletion delete(@NotNull Investigation<?, ?> investigation) {
        UUID investigationId = investigation.getUniqueIdentifier();

        // Read before the case is removed, while it still says who it named.
        Optional<CaseRecordEraser> eraser = plugin.findCaseRecordEraser();
        CompletableFuture<CaseRecordEraser.Outcome> records = eraser.map(found -> found.erase(investigation)
                .whenComplete((_, failure) -> {
                    if (failure != null) {
                        logDeleteFailure("criminal records", investigationId, failure);
                    }
                })).orElse(null);

        plugin.getInvestigationManager().removeInvestigation(investigation);

        CaseTeardown teardown = plugin.getCaseTeardown();
        teardown.tearDown(investigation);

        CompletableFuture<Void> rows = teardown.deleteRows(investigationId)
                .whenComplete((_, failure) -> {
                    if (failure != null) {
                        logDeleteFailure("database rows", investigationId, failure);
                    }
                });
        return new Deletion(records, rows);
    }

    private void logDeleteFailure(@NotNull String what, @NotNull UUID investigationId, @NotNull Throwable throwable) {
        StyledLog.warn(plugin.getComponentLogger(), Component.text(
                "Failed to delete " + what + " of investigation " + investigationId + ": " + throwable.getMessage(),
                NamedTextColor.RED));
    }
}
