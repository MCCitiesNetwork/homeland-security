package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Membership changes pay for indexing; the step bar only reads a detective's own cases. Closed
 * cases stay indexed, just as the old lookup returned them: callers decide which statuses count.
 * All operations share a monitor because boot loading and detective changes can run off-thread.
 */
final class DetectiveInvestigationIndex {
    private final @NotNull Map<UUID, Investigation<?, ?>> cases = new HashMap<>();
    private final @NotNull Map<UUID, Set<UUID>> membersByCase = new HashMap<>();
    private final @NotNull Map<UUID, Set<Investigation<?, ?>>> casesByDetective = new HashMap<>();
    // External Investigation implementations have no membership callback; retain their live reads.
    private final @NotNull Map<UUID, Investigation<?, ?>> unobservableCases = new HashMap<>();

    synchronized void add(@NotNull Investigation<?, ?> investigation) {
        UUID id = investigation.uniqueIdentifier();
        Investigation<?, ?> previous = cases.get(id);
        if (previous != null) {
            remove(previous);
        }
        cases.put(id, investigation);
        if (investigation instanceof InvestigationImp<?, ?> observable) {
            observable.setOnDetectivesChangedCallback(() -> refresh(investigation));
            refresh(investigation);
        } else {
            unobservableCases.put(id, investigation);
        }
    }

    synchronized void remove(@NotNull Investigation<?, ?> investigation) {
        UUID id = investigation.uniqueIdentifier();
        if (cases.get(id) != investigation) {
            return; // A late callback must not remove or re-index a replacement with the same UUID.
        }
        cases.remove(id);
        unobservableCases.remove(id);
        removeMemberships(investigation);
        if (investigation instanceof InvestigationImp<?, ?> observable) {
            observable.setOnDetectivesChangedCallback(() -> {});
        }
    }

    private synchronized void refresh(@NotNull Investigation<?, ?> investigation) {
        UUID id = investigation.uniqueIdentifier();
        if (cases.get(id) != investigation) {
            return;
        }
        removeMemberships(investigation);
        Set<UUID> members = new HashSet<>();
        for (PoliceRole detective : investigation.detectives()) {
            UUID detectiveId = detective.uniqueIdentifier();
            members.add(detectiveId);
            casesByDetective.computeIfAbsent(detectiveId, _ -> new HashSet<>()).add(investigation);
        }
        if (!members.isEmpty()) {
            membersByCase.put(id, members);
        }
    }

    private void removeMemberships(@NotNull Investigation<?, ?> investigation) {
        Set<UUID> members = membersByCase.remove(investigation.uniqueIdentifier());
        if (members == null) {
            return;
        }
        for (UUID detectiveId : members) {
            Set<Investigation<?, ?>> assigned = Objects.requireNonNull(casesByDetective.get(detectiveId),
                    "Every member of a case has a set of cases.");
            assigned.remove(investigation);
            if (assigned.isEmpty()) {
                casesByDetective.remove(detectiveId);
            }
        }
    }

    synchronized @NotNull List<Investigation<?, ?>> get(@NotNull UUID detectiveId) {
        Set<Investigation<?, ?>> assigned = casesByDetective.get(detectiveId);
        if (unobservableCases.isEmpty()) {
            return assigned == null ? List.of() : List.copyOf(assigned);
        }
        List<Investigation<?, ?>> result = assigned == null ? new ArrayList<>() : new ArrayList<>(assigned);
        for (Investigation<?, ?> investigation : unobservableCases.values()) {
            if (investigation.isDetective(detectiveId)) {
                result.add(investigation);
            }
        }
        return List.copyOf(result);
    }

    synchronized boolean contains(@NotNull UUID detectiveId) {
        if (casesByDetective.containsKey(detectiveId)) {
            return true;
        }
        for (Investigation<?, ?> investigation : unobservableCases.values()) {
            if (investigation.isDetective(detectiveId)) {
                return true;
            }
        }
        return false;
    }
}
