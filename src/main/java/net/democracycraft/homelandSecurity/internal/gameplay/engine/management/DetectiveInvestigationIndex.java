package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.InvestigationImp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Membership changes pay for indexing; the step bar only reads a detective's own cases. Closed
 * cases stay indexed, just as the old lookup returned them: callers decide which statuses count.
 * All operations share a monitor because boot loading and detective changes can run off-thread.
 */
final class DetectiveInvestigationIndex {
    private final Map<UUID, Investigation<?, ?>> cases = new HashMap<>();
    private final Map<UUID, Set<UUID>> membersByCase = new HashMap<>();
    private final Map<UUID, Set<Investigation<?, ?>>> casesByDetective = new HashMap<>();
    // External Investigation implementations have no membership callback; retain their live reads.
    private final Map<UUID, Investigation<?, ?>> unobservableCases = new HashMap<>();

    synchronized void add(Investigation<?, ?> investigation) {
        UUID id = investigation.getUniqueIdentifier();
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

    synchronized void remove(Investigation<?, ?> investigation) {
        UUID id = investigation.getUniqueIdentifier();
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

    private synchronized void refresh(Investigation<?, ?> investigation) {
        UUID id = investigation.getUniqueIdentifier();
        if (cases.get(id) != investigation) {
            return;
        }
        removeMemberships(investigation);
        Set<UUID> members = new HashSet<>();
        for (PoliceRole detective : investigation.getDetectives()) {
            UUID detectiveId = detective.getUniqueIdentifier();
            members.add(detectiveId);
            casesByDetective.computeIfAbsent(detectiveId, _ -> new HashSet<>()).add(investigation);
        }
        if (!members.isEmpty()) {
            membersByCase.put(id, members);
        }
    }

    private void removeMemberships(Investigation<?, ?> investigation) {
        Set<UUID> members = membersByCase.remove(investigation.getUniqueIdentifier());
        if (members == null) {
            return;
        }
        for (UUID detectiveId : members) {
            Set<Investigation<?, ?>> assigned = casesByDetective.get(detectiveId);
            assigned.remove(investigation);
            if (assigned.isEmpty()) {
                casesByDetective.remove(detectiveId);
            }
        }
    }

    synchronized List<Investigation<?, ?>> get(UUID detectiveId) {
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

    synchronized boolean contains(UUID detectiveId) {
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
