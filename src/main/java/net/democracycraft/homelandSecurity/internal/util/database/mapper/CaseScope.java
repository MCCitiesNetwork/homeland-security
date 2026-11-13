package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Which murder cases a load reads: every case the boot loads, or one case for review.
 * <p>
 * Every case select takes one, and {@link LiveCases#IN_SCOPE} turns it into SQL, so no select can
 * leave out the type filter or the void filter.
 *
 * @param caseId the one case to read, voided or not; {@code null} for every murder case not voided
 */
public record CaseScope(@Nullable UUID caseId) {

    /** Every murder case that has not been voided whole: what the boot loads. */
    @Contract(value = " -> new", pure = true)
    public static @NotNull CaseScope live() {
        return new CaseScope(null);
    }

    /** The one murder case with this id, voided or not. A case of another type reads as nothing. */
    @Contract(value = "_ -> new", pure = true)
    public static @NotNull CaseScope one(@NotNull UUID caseId) {
        return new CaseScope(caseId);
    }
}
