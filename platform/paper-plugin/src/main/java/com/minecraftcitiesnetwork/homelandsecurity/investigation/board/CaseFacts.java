package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * What the Closed list's find box reads off one case: its reference and the players it names.
 * Worked out only for a find; the filters read the case itself, as it stands.
 *
 * @param caseId  the investigation id
 * @param players every player the case names: the victim, then the suspects, then the detectives
 */
public record CaseFacts(@NotNull UUID caseId, @NotNull Set<UUID> players) {

    /** The facts of a case as it stands now, its players gathered in one pass. */
    public static @NotNull CaseFacts of(@NotNull Investigation<?, ?> investigation) {
        Set<UUID> players = new LinkedHashSet<>();
        players.add(investigation.victim().uniqueIdentifier());
        investigation.perpetrators().forEach(perpetrator -> players.add(perpetrator.uniqueIdentifier()));
        investigation.detectives().forEach(detective -> players.add(detective.uniqueIdentifier()));
        return new CaseFacts(investigation.uniqueIdentifier(), Collections.unmodifiableSet(players));
    }
}
