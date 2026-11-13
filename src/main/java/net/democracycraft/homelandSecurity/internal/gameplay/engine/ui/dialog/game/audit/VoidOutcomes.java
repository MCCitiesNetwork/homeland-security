package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen.Outcome;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReplies;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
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
     * What the voider's {@code result} or {@code failure} comes to.
     * <ul>
     *     <li>It failed: the failure's line on the screen under the confirmation.</li>
     *     <li>The void stands but its records were not cleared: that line, on the nearest screen
     *     {@code landOn} matches.</li>
     *     <li>It went through: {@code done}'s line for what the eraser took off, on the same screen.</li>
     * </ul>
     */
    public static @NotNull Outcome of(@Nullable RecordVoider.Result result,
                                      @Nullable Throwable failure,
                                      @NotNull Predicate<? super NavigableMenu> landOn,
                                      @NotNull Function<CaseRecordEraser.Outcome, Component> done) {
        if (failure != null) {
            return Outcome.done(StatusLine.error(VoidReplies.failureText(failure)));
        }
        RecordVoider.Result finished = Objects.requireNonNull(result, "result");
        if (finished.eraseFailure() != null) {
            return Outcome.onto(StatusLine.error(VoidReplies.recordsNotClearedText(finished.eraseFailure())), landOn);
        }
        // A result whose erase did not fail always carries what the eraser took off.
        return Outcome.onto(StatusLine.ok(done.apply(Objects.requireNonNull(finished.outcome(), "outcome"))), landOn);
    }
}
