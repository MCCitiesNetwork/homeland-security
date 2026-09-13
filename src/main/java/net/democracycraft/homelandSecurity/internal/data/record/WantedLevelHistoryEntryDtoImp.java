package net.democracycraft.homelandSecurity.internal.data.record;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Immutable DTO implementation for wanted level history entries.
 */
public record WantedLevelHistoryEntryDtoImp(
        @NotNull UUID changeUuid,
        @NotNull UUID criminalUniqueIdentifier,
        long changedAtEpochMs,
        int previousWantedLevel,
        int newWantedLevel,
        @Nullable String actorIdentifier,
        @Nullable String reason,
        @Nullable UUID investigationUniqueIdentifier,
        @Nullable String metadata,
        @Nullable Integer sentenceMinutes,
        @Nullable UUID removesChangeUuid
) implements WantedLevelHistoryEntryDto {


    public WantedLevelHistoryEntryDtoImp {
        previousWantedLevel = Math.max(0, previousWantedLevel);
        newWantedLevel = Math.max(0, newWantedLevel);
        sentenceMinutes = sentenceMinutes == null ? null : Math.max(0, sentenceMinutes);
    }

    public static @NotNull WantedLevelHistoryEntryDto create(
            @NotNull UUID criminalUUID,
            int previousLevel,
            int newLevel,
            @Nullable String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUUID,
            @Nullable String metadata
    ){
        return create(criminalUUID, previousLevel, newLevel, actorIdentifier, reason, investigationUUID,
                metadata, null, null);
    }

    public static @NotNull WantedLevelHistoryEntryDto create(
            @NotNull UUID criminalUUID,
            int previousLevel,
            int newLevel,
            @Nullable String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUUID,
            @Nullable String metadata,
            @Nullable Integer sentenceMinutes,
            @Nullable UUID removesChangeUuid
    ){
        return new WantedLevelHistoryEntryDtoImp(
                UUID.randomUUID(),
                criminalUUID,
                System.currentTimeMillis(),
                previousLevel,
                newLevel,
                actorIdentifier,
                reason,
                investigationUUID,
                metadata,
                sentenceMinutes,
                removesChangeUuid
        );
    }
}
