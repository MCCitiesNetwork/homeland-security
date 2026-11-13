package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerSettingsMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerSettingsRow;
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

    public @NotNull CompletableFuture<Void> updateSettings(@NotNull PlayerSettingsRow settings) {
        return database.update(PlayerSettingsMapper.class, mapper -> mapper.upsert(settings));
    }

    /**
     * The player's settings row, or a fresh default when they have none yet. The default is not
     * written back here - the row lands in the table on their first real change.
     */
    public @NotNull CompletableFuture<PlayerSettingsRow> getOrCreateSettings(@NotNull UUID playerUniqueIdentifier) {
        return database.query(PlayerSettingsMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                .thenApply(settings -> settings != null ? settings : new PlayerSettingsRow(
                        playerUniqueIdentifier, DEFAULT_PERFORMANCE_MODE, DEFAULT_CONSENT_TO_KILLS));
    }

    /**
     * Records the performance-mode choice, leaving every other setting as it was.
     * <p>
     * Read-modify-write rather than a plain save: a row is written whole, so building one from a
     * single field would silently reset the settings this caller knows nothing about.
     */
    public @NotNull CompletableFuture<Void> updatePerformanceMode(
            @NotNull UUID playerUniqueIdentifier,
            boolean performanceMode) {
        return getOrCreateSettings(playerUniqueIdentifier)
                .thenCompose(current -> updateSettings(new PlayerSettingsRow(
                        playerUniqueIdentifier, performanceMode, current.consentToKills())));
    }

    /**
     * Records the consent choice, leaving every other setting as it was. See
     * {@link #updatePerformanceMode} for why it reads first.
     */
    public @NotNull CompletableFuture<Void> updateConsentToKills(
            @NotNull UUID playerUniqueIdentifier,
            boolean consentToKills) {
        return getOrCreateSettings(playerUniqueIdentifier)
                .thenCompose(current -> updateSettings(new PlayerSettingsRow(
                        playerUniqueIdentifier, current.performanceMode(), consentToKills)));
    }
}
