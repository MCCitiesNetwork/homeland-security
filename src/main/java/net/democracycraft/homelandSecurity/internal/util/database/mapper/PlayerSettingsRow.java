package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code player_settings}: a player's personal plugin preferences. Grown by columns,
 * not by tables: the next per-player toggle belongs here, next to performance mode.
 *
 * @param consentToKills whether the player has consented to being killed: their death opens no
 *                       case, and so leaves nobody to be charged for it
 */
public record PlayerSettingsRow(
        @NotNull UUID playerUniqueIdentifier,
        boolean performanceMode,
        boolean consentToKills
) {
}
