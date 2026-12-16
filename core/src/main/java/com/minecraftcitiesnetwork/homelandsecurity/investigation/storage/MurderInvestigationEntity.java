package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * One row of {@code MurderInvestigation}, keyed by its case.
 * <p>
 * {@code selfDefence} is a cache: the verdict is worked out again from the attacks on every load.
 * It is stored in {@code isSelfDefence}, so the query selects that column {@code AS selfDefence}.
 */
public record MurderInvestigationEntity(
        @NotNull UUID investigationUniqueIdentifier,
        boolean selfDefence,
        @Nullable UUID corpseClueInvestigationUuid,
        @NotNull String deathCause
) {

    /**
     * What the stored column names: empty when it is blank, so the case is left without one and not
     * built, and {@link DeathCause#UNKNOWN} when it names a cause this plugin does not know.
     */
    public @NotNull Optional<DeathCause> storedDeathCause() {
        if (deathCause == null || deathCause.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(DeathCause.valueOf(deathCause.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            return Optional.of(DeathCause.UNKNOWN);
        }
    }
}
