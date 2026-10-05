package net.democracycraft.homelandSecurity.internal.data.record;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalLong;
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
        @Nullable UUID removesChangeUuid,
        @NotNull OptionalLong fineCents
) implements WantedLevelHistoryEntryDto {


    public WantedLevelHistoryEntryDtoImp {
        previousWantedLevel = Math.max(0, previousWantedLevel);
        newWantedLevel = Math.max(0, newWantedLevel);
        sentenceMinutes = sentenceMinutes == null ? null : Math.max(0, sentenceMinutes);
        // No fine has one form: empty. A zero or negative one is no fine at all.
        fineCents = fineCents == null || fineCents.isEmpty() || fineCents.getAsLong() <= 0L
                ? OptionalLong.empty() : fineCents;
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
                metadata, null, null, OptionalLong.empty());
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
            @Nullable UUID removesChangeUuid,
            @NotNull OptionalLong fineCents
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
                removesChangeUuid,
                fineCents
        );
    }
}
