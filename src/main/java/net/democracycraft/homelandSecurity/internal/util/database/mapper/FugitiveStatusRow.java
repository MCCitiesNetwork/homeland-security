package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code fugitive_status}.
 *
 * @param timeAsFugitive milliseconds spent at large
 */
public record FugitiveStatusRow(
        @NotNull UUID playerUniqueIdentifier,
        long timeAsFugitive,
        boolean isFugitive
) {
}
