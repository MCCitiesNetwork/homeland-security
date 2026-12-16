package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueItemMarks;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueTakeBacks;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.role.police.DetectiveRoleImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import com.minecraftcitiesnetwork.homelandsecurity.util.ItemGives;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseTeardown;

/**
 * What staff can do to a case: set its status, add or remove a detective, set a detective's
 * progress, hand out its item clues, and delete it.
 * {@code /hs admin investigation} and the Case Admin screen both go through here, so the two do the
 * same thing. Every method runs on the main thread.
 */
public record CaseAdministration(@NotNull InvestigationHost plugin) {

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
     * @param records what came off criminal records, or empty when the eraser was not ready and the
     *                records were left as they were
     * @param rows    completes when the case's database rows are deleted
     */
    public record Deletion(@NotNull Optional<CompletableFuture<CaseRecordEraser.Outcome>> records,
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

    /** What clearing a detective's brushed clues did. */
    public enum BrushingCleared {
        /** Their brushed clues were cleared. */
        CLEARED,
        /** They had no clue of the case brushed out and still to analyse. */
        NOTHING_BRUSHED,
        /** A search of the case is running, and counts what was brushed out: nothing was changed. */
        SEARCH_RUNNING,
        /** The case's search was won, and nothing it brushed out is taken back. */
        SEARCH_WON
    }

    /**
     * What clearing a detective's brushed clues did.
     *
     * @param result  what happened
     * @param cleared how many clues were cleared
     */
    public record ClearedBrushing(@NotNull BrushingCleared result, int cleared) {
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
        plugin.investigationManager().saveInDatabase(investigation);
        return new ProgressChange(true, from, progress);
    }

    /** The case's item clues: the clues {@link #giveItemClues} hands out. */
    public static @NotNull List<ItemClue> itemClues(@NotNull MurderInvestigation investigation) {
        return List.copyOf(investigation.clueManager().getCluesByType(ItemClue.class));
    }

    /**
     * Gives {@code admin} a copy of every item clue on the case. What does not fit in the inventory is
     * dropped at their feet, so every one counted was handed over. Each copy names {@code admin} as who
     * it came out for, as every clue item does, so one that burns is never taken back from a detective
     * who brushed the same clue out.
     *
     * @return how many were given; 0 when the case has none
     */
    public static int giveItemClues(@NotNull MurderInvestigation investigation, @NotNull Player admin) {
        int given = 0;
        for (ItemClue clue : itemClues(investigation)) {
            ItemStack copy = clue.item().clone();
            ClueItemMarks.stampBrushedBy(copy, admin.getUniqueId());
            ItemGives.giveOrDrop(admin, copy);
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
        plugin.investigationManager().saveInDatabase(investigation);
        if (status == InvestigationStatus.SOLVED || status == InvestigationStatus.COLD) {
            plugin.investigationProgressManager()
                    .deleteAllProgressForInvestigation(investigation.uniqueIdentifier());
        }
    }

    /** Puts {@code detective} on the case at no progress, and tells them. */
    public @NotNull DetectiveChange addDetective(@NotNull Investigation<?, ?> investigation, @NotNull UUID detective) {
        if (investigation.isDetective(detective)) {
            return DetectiveChange.ALREADY_ON_CASE;
        }
        investigation.assignDetective(new DetectiveRoleImp(detective, 0));
        plugin.investigationManager().saveInDatabase(investigation);
        plugin.detectiveNotificationService().notifyAssignedByAdmin(detective, investigation);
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
        plugin.investigationManager().saveInDatabase(investigation);
        plugin.detectiveNotificationService().notifyUnassignedByAdmin(detective, investigation);

        if (!releasesWhenEmptied(investigation.detectives().size(), investigation.status())) {
            return DetectiveChange.REMOVED;
        }
        // Released now, not on a later tick: the release sets the case back to reported before it
        // returns, so the screen that reports "none left" is rebuilt reading Reported, never Open.
        plugin.investigationLifecycleService()
                .releaseToReported(investigation, plugin.detectiveNotificationConfig().lastDetectiveRemovedReason());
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
     * Clears the item clues {@code detective} brushed out of the case and has not analysed, in every
     * claim of theirs, and takes back what they paid. Their next search buries those clues again.
     * <p>
     * A search does not start while a detective's brushed clue is not on them, and an item the
     * server never reported lost - a crash before the inventory was saved, a plugin that deleted it -
     * leaves the clue brushed with nothing to bring. This is how staff let them search again.
     * Refused while a search of the case runs, which counts those clues, and once the search was won.
     */
    public @NotNull CompletableFuture<ClearedBrushing> clearBrushed(
            @NotNull Investigation<?, ?> investigation, @NotNull UUID detective) {
        ClueTakeBacks takeBacks = new ClueTakeBacks(
                plugin::investigationProgressManager, plugin::investigationAccessHelper, plugin::minigameManager);
        ClueTakeBacks.TakeBack now = takeBacks.now(investigation);
        if (now != ClueTakeBacks.TakeBack.TAKEN_BACK) {
            return CompletableFuture.completedFuture(new ClearedBrushing(refusal(now), 0));
        }
        return takeBacks.unanalysedItemClues(investigation, detective).thenCompose(brushed -> {
            if (brushed.isEmpty()) {
                return CompletableFuture.completedFuture(new ClearedBrushing(BrushingCleared.NOTHING_BRUSHED, 0));
            }
            return takeBacks.takeBack(investigation, detective, brushed).thenApply(done ->
                    done == ClueTakeBacks.TakeBack.TAKEN_BACK
                            ? new ClearedBrushing(BrushingCleared.CLEARED, brushed.size())
                            : new ClearedBrushing(refusal(done), 0));
        });
    }

    /** Why brushed clues are not cleared, for a take-back that does not take them back now. */
    private static @NotNull BrushingCleared refusal(@NotNull ClueTakeBacks.TakeBack takeBack) {
        return takeBack == ClueTakeBacks.TakeBack.SEARCH_WON ? BrushingCleared.SEARCH_WON : BrushingCleared.SEARCH_RUNNING;
    }

    /**
     * Deletes the case outright: its charges and jailings on criminal records, everything it put in
     * the world, every runtime index and every database row. It cannot be undone.
     */
    public @NotNull Deletion delete(@NotNull Investigation<?, ?> investigation) {
        UUID investigationId = investigation.uniqueIdentifier();

        // Read before the case is removed, while it still says who it named.
        Optional<CaseRecordEraser> eraser = plugin.findCaseRecordEraser();
        Optional<CompletableFuture<CaseRecordEraser.Outcome>> records = eraser.map(found -> found.erase(investigation)
                .whenComplete((_, failure) -> {
                    if (failure != null) {
                        logDeleteFailure("criminal records", investigationId, failure);
                    }
                }));

        plugin.investigationManager().removeInvestigation(investigation);

        CaseTeardown teardown = plugin.caseTeardown();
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
        StyledLog.warn(plugin.plugin().getLogger(), "Investigations", "Failed to delete " + what + " of investigation " + investigationId, throwable);
    }
}
