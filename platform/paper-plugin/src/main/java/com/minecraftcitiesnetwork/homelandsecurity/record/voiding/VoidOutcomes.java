package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Where a void, or a clear of its records, lands: the void case and void charge confirmations and
 * the void's detail screen all answer the same three ways.
 */
public final class VoidOutcomes {

    private VoidOutcomes() {
    }

    /**
     * What the voider's {@code voiding} comes to, result or failure.
     * <ul>
     *     <li>It failed: the failure's line on the screen under the confirmation.</li>
     *     <li>The void stands but its records were not cleared: that line, on the nearest screen
     *     {@code landOn} matches.</li>
     *     <li>It went through: {@code done}'s line for what the eraser took off, on the same screen.</li>
     * </ul>
     */
    public static @NotNull CompletableFuture<Outcome> of(
            @NotNull CompletableFuture<RecordVoider.Result> voiding,
            @NotNull Predicate<? super NavigableMenu> landOn,
            @NotNull Function<CaseRecordEraser.Outcome, Component> done) {
        return voiding.handle((result, failure) -> failure != null
                ? Outcome.done(StatusLine.error(VoidReplies.failureText(failure)))
                : of(result, landOn, done));
    }

    private static @NotNull Outcome of(@NotNull RecordVoider.Result result,
                                       @NotNull Predicate<? super NavigableMenu> landOn,
                                       @NotNull Function<CaseRecordEraser.Outcome, Component> done) {
        return switch (result) {
            case RecordVoider.Result.NotCleared notCleared ->
                    Outcome.onto(StatusLine.error(VoidReplies.recordsNotClearedText(notCleared.eraseFailure())), landOn);
            case RecordVoider.Result.NotMarked notMarked ->
                    Outcome.onto(StatusLine.error(VoidReplies.recordsNotClearedText(notMarked.eraseFailure())), landOn);
            case RecordVoider.Result.Cleared cleared ->
                    Outcome.onto(StatusLine.ok(done.apply(cleared.outcome())), landOn);
        };
    }
}
