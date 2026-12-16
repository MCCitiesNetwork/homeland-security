package com.minecraftcitiesnetwork.homelandsecurity.api.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.jetbrains.annotations.NotNull;

/**
 * Result of a jailing operation: either the player was jailed, in a region, or the jailing was refused.
 * Callers {@code switch} over the two.
 */
public sealed interface JailResult {

    /**
     * The player was jailed.
     *
     * @param jailRegion the jail region the player was sent to
     */
    record Jailed(@NotNull Region jailRegion) implements JailResult {
    }

    /**
     * The player was not jailed. Each reason is a record of its own.
     */
    sealed interface Refused extends JailResult {
    }

    /** No jail region is available. */
    record NoRegionsAvailable() implements Refused {
    }

    /** The jail region has no teleport location configured. */
    record NoTeleportLocation() implements Refused {
    }

    /** The player is offline. */
    record PlayerOffline() implements Refused {
    }

    /**
     * The target is already serving a sentence and is not a fugitive: only fugitives may be jailed
     * while already sentenced (recapture).
     */
    record AlreadyJailed() implements Refused {
    }

    /**
     * The requested sentence length is zero or negative. A zero-length sentence would expire on the next
     * serving tick and wipe the wanted level - an instant accidental pardon - so the API refuses it
     * regardless of the caller.
     */
    record InvalidSentence() implements Refused {
    }

    /**
     * Any other refusal.
     *
     * @param messageKey the message key
     */
    record Failed(@NotNull String messageKey) implements Refused {
    }

    /**
     * Creates a successful jail result.
     *
     * @param region the jail region the player was sent to
     * @return a successful JailResult
     */
    static @NotNull JailResult success(@NotNull Region region) {
        return new Jailed(region);
    }

    /**
     * Creates a failed jail result due to no available regions.
     *
     * @return a failed JailResult
     */
    static @NotNull JailResult noRegionsAvailable() {
        return new NoRegionsAvailable();
    }

    /**
     * Creates a failed jail result due to no teleport location configured.
     *
     * @return a failed JailResult
     */
    static @NotNull JailResult noTeleportLocation() {
        return new NoTeleportLocation();
    }

    /**
     * Creates a failed jail result due to player being offline.
     *
     * @return a failed JailResult
     */
    static @NotNull JailResult playerOffline() {
        return new PlayerOffline();
    }

    /**
     * Creates a failed jail result because the target is already serving a sentence and is not a
     * fugitive.
     *
     * @return a failed JailResult
     */
    static @NotNull JailResult alreadyJailed() {
        return new AlreadyJailed();
    }

    /**
     * Creates a failed jail result with a custom message key.
     *
     * @param messageKey the message key
     * @return a failed JailResult
     */
    static @NotNull JailResult failure(@NotNull String messageKey) {
        return new Failed(messageKey);
    }

    /**
     * Creates a failed jail result because the requested sentence length is zero or negative.
     *
     * @return a failed JailResult
     */
    static @NotNull JailResult invalidSentence() {
        return new InvalidSentence();
    }
}
