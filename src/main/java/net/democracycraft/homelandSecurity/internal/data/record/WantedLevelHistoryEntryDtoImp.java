package net.democracycraft.homelandSecurity.internal.data.record;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for wanted level history entries.
 */
public record WantedLevelHistoryEntryDtoImp(
        UUID criminalUniqueIdentifier,
        long capturedAtEpochMs,
        int wantedLevelAtCapture,
        UUID capturedByUniqueIdentifier
) implements WantedLevelHistoryEntryDto {

    public WantedLevelHistoryEntryDtoImp(
            @NotNull UUID criminalUniqueIdentifier,
            long capturedAtEpochMs,
            int wantedLevelAtCapture,
            @NotNull UUID capturedByUniqueIdentifier
    ) {
        this.criminalUniqueIdentifier = Objects.requireNonNull(criminalUniqueIdentifier, "criminalUniqueIdentifier");
        this.capturedAtEpochMs = capturedAtEpochMs;
        this.wantedLevelAtCapture = Math.max(0, wantedLevelAtCapture);
        this.capturedByUniqueIdentifier = Objects.requireNonNull(capturedByUniqueIdentifier, "capturedByUniqueIdentifier");
    }

    @Override
    public @NotNull UUID criminalUniqueIdentifier() {
        return criminalUniqueIdentifier;
    }

    @Override
    public long capturedAtEpochMs() {
        return capturedAtEpochMs;
    }

    @Override
    public int wantedLevelAtCapture() {
        return wantedLevelAtCapture;
    }

    @Override
    public @NotNull UUID capturedByUniqueIdentifier() {
        return capturedByUniqueIdentifier;
    }
}
