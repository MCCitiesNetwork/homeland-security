package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Which of a detective's cases still owes a search.
 * <p>
 * Finishing the search minigame used to move the steps straight on to the scanner, because the step
 * sequence only ever looks at the one case the action bar follows. A detective holding two open
 * cases was therefore sent to analyse evidence while a second crime scene stood unsearched - and a
 * scene that is never searched goes cold on its own clock. This rule is what sends them to the other
 * scene first.
 * <p>
 * Pure on purpose: it decides where a player is told to go, so it is a function of the cases and the
 * detective, and nothing else.
 */
public final class UnsearchedCaseSelection {

    private UnsearchedCaseSelection() {
    }

    /**
     * The case whose scene this detective should search next.
     * <p>
     * The case the steps already follow wins whenever it is still unsearched, which is what keeps
     * the existing "whichever was chosen last owns the steps" rule intact: finishing a search on one
     * case must never quietly move a detective off the case they picked. Only once the followed case
     * has nothing left to search does another take over, and then it is the first unsearched one the
     * investigation manager lists - the same tie-break the action bar's own fallback scan uses.
     * <p>
     * Empty means every case this detective holds has been searched, and the steps carry on to the
     * scanner exactly as they do today.
     *
     * @param cases                                the cases to choose from, in the investigation
     *                                             manager's listing order
     * @param detectiveUniqueIdentifier            the detective; a case they are not a detective on
     *                                             is never chosen, however open it is
     * @param followedInvestigationUniqueIdentifier the case the steps follow right now
     * @return the case to search next, or empty when none is left unsearched
     */
    public static @NotNull Optional<Investigation<?, ?>> nextCaseToSearch(
            @NotNull Collection<? extends Investigation<?, ?>> cases,
            @NotNull UUID detectiveUniqueIdentifier,
            @NotNull UUID followedInvestigationUniqueIdentifier
    ) {
        Objects.requireNonNull(followedInvestigationUniqueIdentifier, "followedInvestigationUniqueIdentifier");
        return choose(cases, detectiveUniqueIdentifier,
                candidate -> candidate.uniqueIdentifier().equals(followedInvestigationUniqueIdentifier));
    }

    /**
     * The case whose scene this detective should search next, when the steps follow no case: the first
     * unsearched one the investigation manager lists.
     *
     * @param cases                     the cases to choose from, in the investigation manager's listing order
     * @param detectiveUniqueIdentifier the detective; a case they are not a detective on is never chosen
     * @return the case to search next, or empty when none is left unsearched
     */
    public static @NotNull Optional<Investigation<?, ?>> nextCaseToSearch(
            @NotNull Collection<? extends Investigation<?, ?>> cases,
            @NotNull UUID detectiveUniqueIdentifier
    ) {
        return choose(cases, detectiveUniqueIdentifier, _ -> false);
    }

    private static @NotNull Optional<Investigation<?, ?>> choose(
            @NotNull Collection<? extends Investigation<?, ?>> cases,
            @NotNull UUID detectiveUniqueIdentifier,
            @NotNull Predicate<Investigation<?, ?>> isFollowed
    ) {
        Objects.requireNonNull(cases, "cases");
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");

        Investigation<?, ?> firstUnsearched = null;

        for (Investigation<?, ?> candidate : cases) {
            if (candidate == null || !candidate.isDetective(detectiveUniqueIdentifier)) {
                continue;
            }
            // OPEN and nothing else: a scene is searchable only while the case is claimed and its
            // search has not happened yet, so this is exactly "still owes a search".
            if (!candidate.status().isSearchable()) {
                continue;
            }
            if (isFollowed.test(candidate)) {
                return Optional.of(candidate); // already on it; the detective's own choice stands
            }
            if (firstUnsearched == null) {
                firstUnsearched = candidate;
            }
        }

        return Optional.ofNullable(firstUnsearched);
    }
}
