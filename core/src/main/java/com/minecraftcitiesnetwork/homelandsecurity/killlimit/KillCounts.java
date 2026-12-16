package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;

/**
 * The kills counted against one player at one moment, as {@link KillLimitManager#killsOf} reads them.
 *
 * @param perVictim each victim with at least one kill still counted, and how many
 * @param total     the kills counted across every victim, on the total ledger's own clock
 */
public record KillCounts(@NotNull Map<UUID, Integer> perVictim, int total) {

    /** No kills counted. */
    public static final @NotNull KillCounts NONE = new KillCounts(Map.of(), 0);

    public KillCounts {
        perVictim = Map.copyOf(perVictim);
    }
}
