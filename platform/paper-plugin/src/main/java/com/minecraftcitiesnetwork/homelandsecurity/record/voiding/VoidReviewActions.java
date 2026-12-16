package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * What a reviewer may do with one void now. The review screen shows a button for each true answer
 * and leaves the rest out, and every handler asks again before it acts.
 * <p>
 * The reinstate, clear, delete and uphold answers come from {@link VoidRules#reviewRefusal}, the rule
 * {@link RecordVoider} refuses by, so the screen never offers what the voider would refuse. A void
 * whose records are not cleared offers Clear Records alone: reinstating it could file its charges
 * twice, and deleting its case would leave them pointing at a case that is gone.
 *
 * @param openCase     the void names a case to open. A charge filed by hand has none
 * @param reinstate    its charges can be filed again and the void deleted
 * @param clearRecords the eraser can be run again, because the records were not cleared
 * @param delete       the voided case can be deleted outright
 * @param uphold       the void can be marked upheld: its records are cleared and nobody upheld it yet
 */
public record VoidReviewActions(boolean openCase, boolean reinstate, boolean clearRecords, boolean delete,
        boolean uphold) {

    /** Nothing at all: the void is gone, or the viewer may not review. */
    public static final @NotNull VoidReviewActions NONE = new VoidReviewActions(false, false, false, false, false);

    /**
     * @param current    the void as the registry holds it now, or empty when it is gone
     * @param mayReview  whether the viewer holds the review node
     * @param adminTools whether the viewer holds the admin tools node, which deleting also needs
     */
    public static @NotNull VoidReviewActions of(@NotNull Optional<RecordVoid> current, boolean mayReview,
            boolean adminTools) {
        if (!mayReview || current.isEmpty()) {
            return NONE;
        }
        return new VoidReviewActions(
                current.get().caseId().isPresent(),
                VoidRules.reviewRefusal(current, VoidRules.ReviewAction.REINSTATE).isEmpty(),
                VoidRules.reviewRefusal(current, VoidRules.ReviewAction.CLEAR_RECORDS).isEmpty(),
                adminTools && VoidRules.reviewRefusal(current, VoidRules.ReviewAction.DELETE_CASE).isEmpty(),
                VoidRules.reviewRefusal(current, VoidRules.ReviewAction.UPHOLD).isEmpty());
    }
}
