package com.minecraftcitiesnetwork.homelandsecurity.api.jail;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * A player's outstanding sentence, as it stood when it was read.
 * <p>
 * The times change while the sentence is served, so a copy goes stale. Read what is left through
 * {@link JailingManager#getRemainingSentenceMs}.
 */
public interface SentenceSnapshot {

    /** The jailing this sentence began with. */
    @NotNull UUID changeUuid();

    /** Who is serving it. */
    @NotNull UUID criminalUniqueIdentifier();

    /** When they were jailed, in epoch milliseconds. */
    long eventAtEpochMs();

    /** Who jailed them, as the audit trail writes it. Empty when nobody was recorded. */
    @NotNull Optional<String> actorIdentifier();

    /** Why they were jailed. Empty when no reason was recorded. */
    @NotNull Optional<String> reason();

    /** The jail they were sent to. Empty when none was named. */
    @NotNull Optional<String> jailRegionIdentifier();

    /** The sentence as it was handed down, in milliseconds. Empty when none was recorded. */
    @NotNull OptionalLong sentenceLengthMs();

    /** What was left when the sentence was last checked, in milliseconds. Empty when never checked. */
    @NotNull OptionalLong remainingMs();

    /** When it was last checked, in epoch milliseconds. Empty when never checked. */
    @NotNull OptionalLong checkpointAtEpochMs();

    /** Whether time is running off it: only while the player is online. */
    boolean serving();
}
