package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code InvestigationSessionClue}: a clue a progress session has acted on.
 * <p>
 * Brushing a clue out of the crime scene and analysing it with the investigation scanner are
 * different acts on the same clue, so a clue may appear twice for one session, once per
 * {@code discoveryType}. The key is the entry itself for the same reason: keyed by session, only
 * one clue per session would survive.
 *
 * @param discoveryType {@code BRUSHED} (uncovered at the crime scene) or {@code SCANNED}
 *                      (analysed with the investigation scanner)
 */
public record InvestigationSessionClueEntity(
        @NotNull UUID entryId,
        @NotNull UUID sessionId,
        @NotNull UUID clueId,
        @NotNull String discoveryType,
        long discoveredAtEpochMs
) {
}
