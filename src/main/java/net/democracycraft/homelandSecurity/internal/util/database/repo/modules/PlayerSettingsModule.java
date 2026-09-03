package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerSettingsDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerSettingsDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerSettingsDaoRepository;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class PlayerSettingsModule {

    /** A player who has never chosen: rendering less is the right guess. */
    private static final boolean DEFAULT_PERFORMANCE_MODE = true;

    /** A player who has never chosen: their death is a crime until they say otherwise. */
    private static final boolean DEFAULT_CONSENT_TO_KILLS = false;

    private final @NotNull PlayerSettingsDaoRepository repository;

    public PlayerSettingsModule(@NotNull PlayerSettingsDaoRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public @NotNull CompletableFuture<Void> updateSettings(@NotNull PlayerSettingsDao settings) {
        return repository.saveAsync(settings).thenRun(() -> {});
    }

    /**
     * The player's settings row, or a fresh default when they have none yet. The default is not
     * written back here - the row lands in the table on their first real change.
     */
    public @NotNull CompletableFuture<PlayerSettingsDao> getOrCreateSettings(@NotNull UUID playerUniqueIdentifier) {
        return repository.findByColumnAsync("player_unique_identifier", playerUniqueIdentifier)
                .thenApply(list -> list.stream().findFirst().orElse(buildSettingsEntry(
                        playerUniqueIdentifier, DEFAULT_PERFORMANCE_MODE, DEFAULT_CONSENT_TO_KILLS)));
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
                .thenCompose(current -> updateSettings(buildSettingsEntry(
                        playerUniqueIdentifier, performanceMode, current.isConsentToKills())));
    }

    /**
     * Records the consent choice, leaving every other setting as it was. See
     * {@link #updatePerformanceMode} for why it reads first.
     */
    public @NotNull CompletableFuture<Void> updateConsentToKills(
            @NotNull UUID playerUniqueIdentifier,
            boolean consentToKills) {
        return getOrCreateSettings(playerUniqueIdentifier)
                .thenCompose(current -> updateSettings(buildSettingsEntry(
                        playerUniqueIdentifier, current.isPerformanceMode(), consentToKills)));
    }

    @Contract("_,_,_ -> new")
    public static @NotNull PlayerSettingsDao buildSettingsEntry(
            @NotNull UUID playerUniqueIdentifier,
            boolean performanceMode,
            boolean consentToKills
    ) {
        return PlayerSettingsDaoImpl.builder()
                .playerUniqueIdentifier(playerUniqueIdentifier)
                .performanceMode(performanceMode)
                .consentToKills(consentToKills)
                .build();
    }
}
