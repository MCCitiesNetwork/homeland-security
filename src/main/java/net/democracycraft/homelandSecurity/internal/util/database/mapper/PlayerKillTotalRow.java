package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code player_kill_totals}: how many kills one player carries across all victims,
 * with its own decay checkpoint. Separate from the per-victim pairs: its own count, its own clock,
 * its own configured period. One kill falls off every period, and a row at zero is deleted.
 */
public record PlayerKillTotalRow(
        @NotNull UUID killerUniqueIdentifier,
        int killCount,
        long lastDecayAtEpochMs
) {
}
