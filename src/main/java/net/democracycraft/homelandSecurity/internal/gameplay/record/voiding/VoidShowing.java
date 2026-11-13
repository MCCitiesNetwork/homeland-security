package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.util.Identified;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Which voids the Voided list shows: the "Showing" option. The list opens on {@link #OPENING}, and
 * always reads oldest first.
 */
public enum VoidShowing implements Identified {
    /** The voids nobody has marked upheld. */
    TO_REVIEW("to-review", recordVoid -> !recordVoid.isUpheld()),
    /** The voids a reviewer marked upheld. */
    UPHELD("upheld", RecordVoid::isUpheld),
    /** The voids whose records still carry their wanted points. */
    RECORDS_NOT_CLEARED("records-not-cleared", recordVoid -> !recordVoid.recordsErased()),
    /** Every void. */
    ALL("all", _ -> true);

    /** The option the list opens on. */
    public static final VoidShowing OPENING = TO_REVIEW;

    /** The list's order: oldest void first. Two voided in the same millisecond keep one order. */
    public static final Comparator<RecordVoid> OLDEST_FIRST = Comparator.comparingLong(RecordVoid::voidedAtEpochMs)
            .thenComparing(RecordVoid::voidUuid);

    private final @NotNull String id;
    private final @NotNull Predicate<RecordVoid> test;

    VoidShowing(@NotNull String id, @NotNull Predicate<RecordVoid> test) {
        this.id = id;
        this.test = test;
    }

    /** The option's id in the dialog. */
    public @NotNull String id() {
        return id;
    }

    /** The option with this id, or empty when there is none. */
    public static @NotNull Optional<VoidShowing> fromId(@Nullable String id) {
        return Identified.byId(VoidShowing.class, id);
    }

    /** Whether the option shows this void. */
    public boolean shows(@NotNull RecordVoid recordVoid) {
        return test.test(recordVoid);
    }

    /**
     * What the list shows for this option, the text found and the page.
     *
     * @param page  the page, from 1
     */
    public @NotNull ListQuery<RecordVoid> query(@NotNull String find, int page) {
        return new ListQuery<>(find, List.of(this::shows), OLDEST_FIRST, page);
    }

    /**
     * The text the find box is matched against: the case reference, with and without its hyphen, the
     * players the void named, and who voided it.
     *
     * @param name a player's name
     */
    public static @NotNull String searchable(@NotNull RecordVoid recordVoid, @NotNull Function<UUID, String> name) {
        StringBuilder text = new StringBuilder();
        if (recordVoid.caseId() != null) {
            String reference = CaseReference.of(recordVoid.caseId());
            text.append(reference).append(' ').append(reference.replace("-", ""));
        }
        for (UUID criminal : recordVoid.criminals()) {
            text.append(' ').append(name.apply(criminal));
        }
        return text.append(' ').append(name.apply(recordVoid.voidedBy())).toString();
    }
}
