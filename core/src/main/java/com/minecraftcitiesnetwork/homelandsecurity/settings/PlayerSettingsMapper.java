package com.minecraftcitiesnetwork.homelandsecurity.settings;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads and writes {@code PlayerSettings}.
 */
public interface PlayerSettingsMapper {

    @NotNull Optional<PlayerSettingsEntity> select(@NotNull UUID player);

    /**
     * Sets performance mode and touches nothing else. A player with no row gets one, with consent
     * as {@code consentIfNew}.
     */
    void setPerformanceMode(@NotNull UUID player, boolean performanceMode, boolean consentIfNew);

    /**
     * Sets consent and touches nothing else. A player with no row gets one, with performance mode
     * as {@code performanceModeIfNew}.
     */
    void setConsentToKills(@NotNull UUID player, boolean consentToKills, boolean performanceModeIfNew);
}
