package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import org.jetbrains.annotations.NotNull;

/**
 * The SQL that limits a case select to its {@link CaseScope}. No mapper writes these conditions
 * itself.
 * <p>
 * Every murder-case query the boot sends leaves voided cases out, not only the one for the cases:
 * filtered in the base query alone, the boot would still fetch a voided case's attacks, clues and
 * detectives and then drop them. A query for one case by its id leaves the void filter off, so a
 * voided case can still be loaded for review.
 */
public final class LiveCases {

    /** Murder cases only, whichever the scope. */
    private static final @NotNull String MURDER_TYPE = "i.`investigationType` = 'MURDER'";

    /** Leaves out every case voided whole. A voided charge leaves its case in. */
    private static final @NotNull String NOT_VOIDED = "NOT EXISTS (SELECT 1 FROM `RecordVoid` v"
            + " WHERE v.`voidKind` = 'CASE'"
            + " AND v.`investigationUniqueIdentifier` = i.`investigationUniqueIdentifier`)";

    /** The one case the scope names. */
    private static final @NotNull String ONE_CASE = "i.`investigationUniqueIdentifier` = #{scope.caseId}";

    /**
     * The {@code WHERE} clause of a case select. The select must be a {@code <script>}, join
     * {@code Investigation} as {@code i}, and take its {@link CaseScope} as {@code @Param("scope")}.
     */
    public static final @NotNull String IN_SCOPE = "\nWHERE " + MURDER_TYPE + " AND <choose>"
            + "<when test=\"scope.caseId != null\">" + ONE_CASE + "</when>"
            + "<otherwise>" + NOT_VOIDED + "</otherwise>"
            + "</choose>\n";

    private LiveCases() {
    }
}
