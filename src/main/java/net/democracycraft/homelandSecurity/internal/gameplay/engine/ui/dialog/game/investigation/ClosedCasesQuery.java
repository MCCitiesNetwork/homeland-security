package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.util.Identified;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What the Closed list can be asked: text to find, how far back to look, and which result to keep.
 * <p>
 * No time is stored for when a case closed, so the period is measured from the victim's death.
 */
public final class ClosedCasesQuery {

    private static final long DAY_MS = 86_400_000L;

    /** How far back the list looks. */
    public enum Period implements Identified {
        LAST_7_DAYS("7d", 7),
        LAST_30_DAYS("30d", 30),
        LAST_90_DAYS("90d", 90),
        ALL_TIME("all", 0);

        private final @NotNull String id;
        private final int days;

        Period(@NotNull String id, int days) {
            this.id = id;
            this.days = days;
        }

        /** The option's id in the dialog. */
        public @NotNull String id() {
            return id;
        }

        /** Whether a death at {@code diedAtEpochMs} falls in the period ending at {@code nowEpochMs}. */
        public boolean keeps(long diedAtEpochMs, long nowEpochMs) {
            return days == 0 || diedAtEpochMs >= nowEpochMs - days * DAY_MS;
        }

        /** The period with this id, or empty for any other text. */
        public static @NotNull Optional<Period> fromId(@Nullable String id) {
            return Identified.byId(Period.class, id);
        }
    }

    /** Which closed cases to keep, by how they ended. */
    public enum Result implements Identified {
        SOLVED("solved", EnumSet.of(InvestigationStatus.SOLVED)),
        COLD("cold", EnumSet.of(InvestigationStatus.COLD)),
        ALL("all", EnumSet.of(InvestigationStatus.SOLVED, InvestigationStatus.COLD));

        private final @NotNull String id;
        private final @NotNull Set<InvestigationStatus> statuses;

        Result(@NotNull String id, @NotNull Set<InvestigationStatus> statuses) {
            this.id = id;
            this.statuses = statuses;
        }

        /** The option's id in the dialog. */
        public @NotNull String id() {
            return id;
        }

        public boolean keeps(@NotNull InvestigationStatus status) {
            return statuses.contains(status);
        }

        /** The result with this id, or empty for any other text. */
        public static @NotNull Optional<Result> fromId(@Nullable String id) {
            return Identified.byId(Result.class, id);
        }
    }

    private ClosedCasesQuery() {
    }

    /**
     * The query for the Closed list, reading each case's death and status as they stand now, so a
     * case whose status an admin changed is filtered by its new one. It sorts nothing: the cases come
     * newest death first, as {@link CaseBoardContents} holds them.
     *
     * @param find       a reference or a name, or part of one; blank finds every case
     * @param nowEpochMs the time the period ends at
     */
    public static @NotNull ListQuery<Investigation<?, ?>> of(@NotNull String find, @NotNull Period period,
                                                             @NotNull Result result, long nowEpochMs, int page) {
        List<Predicate<Investigation<?, ?>>> filters = List.of(
                investigation -> period.keeps(CaseFind.diedAtOf(investigation), nowEpochMs),
                investigation -> result.keeps(investigation.getStatus()));
        return new ListQuery<>(find, filters, ListQuery.keepOrder(), page);
    }
}
