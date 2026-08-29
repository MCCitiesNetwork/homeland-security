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
 */
public record JailResult(
        boolean success,
        @Nullable Region jailRegion
) {

    /**
     * Creates a successful jail result.
     *
     * @param region the jail region the player was sent to
     * @return a successful JailResult
     */
    public static @NotNull JailResult success(@NotNull Region region) {
        return new JailResult(true, region);
    }

    /**
     * Creates a failed jail result due to no available regions.
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult noRegionsAvailable() {
        return new JailResult(false, null);
    }

    /**
     * Creates a failed jail result due to no teleport location configured.
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult noTeleportLocation() {
        return new JailResult(false, null);
    }

    /**
     * Creates a failed jail result due to player being offline.
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult playerOffline() {
        return new JailResult(false, null);
    }

    /**
     * Creates a failed jail result because the target is already serving a sentence and is not a
     * fugitive — only fugitives may be jailed while already sentenced (recapture).
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult alreadyJailed() {
        return new JailResult(false, null);
    }

    /**
     * Creates a failed jail result with a custom message key.
     *
     * @param messageKey the message key
     * @return a failed JailResult
     */
    public static @NotNull JailResult failure(@NotNull String messageKey) {
        return new JailResult(false, null);
    }

    /**
     * Creates a failed jail result because the requested sentence length is zero or negative.
     * A zero-length sentence would expire on the next serving tick and wipe the wanted level —
     * an instant accidental pardon — so the API refuses it regardless of the caller.
     *
     * @return a failed JailResult
     */
    public static @NotNull JailResult invalidSentence() {
        return new JailResult(false, null);
    }
}
