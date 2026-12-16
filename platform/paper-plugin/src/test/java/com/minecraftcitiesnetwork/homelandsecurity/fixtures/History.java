package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Wanted and jail history entries, written the short way: a value a test leaves out is {@code null}
 * here and absent in the entry, as a stored row that never had it.
 */
public final class History {

    private History() {
    }

    /** An entry with no victim named and no rule recorded. */
    public static WantedLevelHistoryEntryDto entry(UUID changeUuid, UUID criminal, long changedAt, int previousLevel, int newLevel,
            String actor, String reason, UUID caseId, String metadata, Integer sentenceMinutes, UUID removes, OptionalLong fineCents) {
        return entry(changeUuid, criminal, changedAt, previousLevel, newLevel, actor, reason, caseId, metadata,
                sentenceMinutes, removes, fineCents, null, null);
    }

    public static WantedLevelHistoryEntryDto entry(UUID changeUuid, UUID criminal, long changedAt, int previousLevel, int newLevel,
            String actor, String reason, UUID caseId, String metadata, Integer sentenceMinutes, UUID removes, OptionalLong fineCents,
            UUID victim, ChargeJudgement judgedBy) {
        return new WantedLevelHistoryEntryDto(changeUuid, criminal, changedAt, previousLevel, newLevel,
                Optional.ofNullable(actor), Optional.ofNullable(reason), Optional.ofNullable(caseId),
                Optional.ofNullable(metadata),
                sentenceMinutes == null ? OptionalInt.empty() : OptionalInt.of(sentenceMinutes),
                Optional.ofNullable(removes), fineCents, Optional.ofNullable(victim), Optional.ofNullable(judgedBy));
    }

    public static JailHistoryDto jail(UUID changeUuid, UUID criminal, JailHistoryDto.JailHistoryType type, long at,
            String actor, String reason, String region, Long sentenceLengthMs, String metadata, Long remainingMs,
            Long checkpointAt, Boolean serving) {
        return new JailHistoryDto(changeUuid, criminal, type, at,
                Optional.ofNullable(actor), Optional.ofNullable(reason), Optional.ofNullable(region),
                sentenceLengthMs == null ? OptionalLong.empty() : OptionalLong.of(sentenceLengthMs),
                Optional.ofNullable(metadata),
                remainingMs == null ? OptionalLong.empty() : OptionalLong.of(remainingMs),
                checkpointAt == null ? OptionalLong.empty() : OptionalLong.of(checkpointAt),
                Boolean.TRUE.equals(serving));
    }
}
