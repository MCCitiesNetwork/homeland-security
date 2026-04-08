package net.democracycraft.homelandSecurity.api.gameplay.jail;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Result of a jailing operation.
 * <p>
 * Contains information about whether the operation succeeded,
 * the jail region used (if successful), and a message key for feedback.
 *
 * @param success    whether the jailing operation was successful
 * @param jailRegion the jail region the player was sent to, or null if failed
 * @param messageKey a key identifying the result message for localization
 */
public record JailResult(
        boolean success,
        @Nullable Region jailRegion,
        @NotNull String messageKey
) {

    /**
     * Creates a successful jail result.
     *
     * @param region the jail region the player was sent to
     * @return a successful JailResult
     */
    public static @NotNull JailResult success(@NotNull Region region) {
        return new JailResult(true, region, "jail.success");
    }

    /**
     * Creates a failed jail result due to no available regions.
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult noRegionsAvailable() {
        return new JailResult(false, null, "jail.error.no_regions");
    }

    /**
     * Creates a failed jail result due to no teleport location configured.
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult noTeleportLocation() {
        return new JailResult(false, null, "jail.error.no_teleport_location");
    }

    /**
     * Creates a failed jail result due to player being offline.
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult playerOffline() {
        return new JailResult(false, null, "jail.error.player_offline");
    }

    /**
     * Creates a failed jail result with a custom message key.
     *
     * @param messageKey the message key
     * @return a failed JailResult
     */
    public static @NotNull JailResult failure(@NotNull String messageKey) {
        return new JailResult(false, null, messageKey);
    }
}
