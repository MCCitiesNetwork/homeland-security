package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.SentenceSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/** A sentence as it stood when it was read, copied from the jail history entry that holds it. */
record SentenceSnapshotImp(
        @NotNull UUID changeUuid,
        @NotNull UUID criminalUniqueIdentifier,
        long eventAtEpochMs,
        @NotNull Optional<String> actorIdentifier,
        @NotNull Optional<String> reason,
        @NotNull Optional<String> jailRegionIdentifier,
        @NotNull OptionalLong sentenceLengthMs,
        @NotNull OptionalLong remainingMs,
        @NotNull OptionalLong checkpointAtEpochMs,
        boolean serving
) implements SentenceSnapshot {

    /**
     * The sentence a jail history entry holds. The entry is where a stored row's empty columns become
     * empty values ({@code JailingManagerImp.entryOf}), so a column is converted in one place.
     */
    static @NotNull SentenceSnapshotImp of(@NotNull JailHistoryDto entry) {
        return new SentenceSnapshotImp(
                entry.changeUuid(),
                entry.criminalUniqueIdentifier(),
                entry.eventAtEpochMs(),
                entry.actorIdentifier(),
                entry.reason(),
                entry.jailRegionIdentifier(),
                entry.sentenceLengthMs(),
                entry.remainingMs(),
                entry.checkpointAtEpochMs(),
                entry.serving()
        );
    }

}
