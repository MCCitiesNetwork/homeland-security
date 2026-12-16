package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code FugitiveStatus}.
 *
 * @param timeAsFugitive milliseconds spent at large
 */
public record FugitiveStatusEntity(
        @NotNull UUID playerUniqueIdentifier,
        long timeAsFugitive,
        boolean isFugitive
) {
}
