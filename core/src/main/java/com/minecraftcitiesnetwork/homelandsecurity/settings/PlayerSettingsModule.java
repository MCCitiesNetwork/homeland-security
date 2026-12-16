package com.minecraftcitiesnetwork.homelandsecurity.settings;

import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class PlayerSettingsModule {

    /** A player who has never chosen: rendering less is the right guess. */
    private static final boolean DEFAULT_PERFORMANCE_MODE = true;

    /** A player who has never chosen: their death is a crime until they say otherwise. */
    private static final boolean DEFAULT_CONSENT_TO_KILLS = false;

    private final @NotNull HomelandDatabase database;

    public PlayerSettingsModule(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * The player's settings row, or a fresh default when they have none yet. The default is not
     * written back here - the row lands in the table on their first real change.
     */
    public @NotNull CompletableFuture<PlayerSettingsEntity> getOrCreateSettings(@NotNull UUID playerUniqueIdentifier) {
        return database.query(PlayerSettingsMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                .thenApply(settings -> settings.orElseGet(() -> new PlayerSettingsEntity(
                        playerUniqueIdentifier, DEFAULT_PERFORMANCE_MODE, DEFAULT_CONSENT_TO_KILLS)));
    }

    /**
     * Records the performance-mode choice, leaving every other setting as it was.
     * <p>
     * One statement that writes one column. It used to read the row and write it back whole, and
     * the settings screen saves both settings at once: both saves read the old row, and whichever
     * wrote last put the other's old value back. The screen showed both changes and the table kept
     * one.
     */
    public @NotNull CompletableFuture<Void> updatePerformanceMode(
            @NotNull UUID playerUniqueIdentifier,
            boolean performanceMode) {
        return database.update(PlayerSettingsMapper.class,
                mapper -> mapper.setPerformanceMode(playerUniqueIdentifier, performanceMode, DEFAULT_CONSENT_TO_KILLS));
    }

    /**
     * Records the consent choice, leaving every other setting as it was. See
     * {@link #updatePerformanceMode} for why it is one statement.
     */
    public @NotNull CompletableFuture<Void> updateConsentToKills(
            @NotNull UUID playerUniqueIdentifier,
            boolean consentToKills) {
        return database.update(PlayerSettingsMapper.class,
                mapper -> mapper.setConsentToKills(playerUniqueIdentifier, consentToKills, DEFAULT_PERFORMANCE_MODE));
    }
}
