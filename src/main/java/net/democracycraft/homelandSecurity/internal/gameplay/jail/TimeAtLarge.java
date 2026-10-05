package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * How long each fugitive has been at large, counted while they are online.
 * <p>
 * This is what an escape costs. The law charges a minute in jail for each minute spent unlawfully
 * outside custody, so a recapture adds exactly this to the sentence they ran from.
 * <p>
 * Only online time counts. A fugitive who logs off is not out there running, and counting it would
 * turn a weekend away into days in a cell. {@link #stop} is called when they leave and
 * {@link #start} again when they come back, carrying what was counted before.
 */
final class TimeAtLarge {

    /** Time already counted, as of {@code since}. */
    private record Count(long countedMs, long since) {

        long at(long now) {
            return countedMs + Math.max(0L, now - since);
        }
    }

    private final @NotNull LongSupplier clock;
    private final @NotNull Map<UUID, Count> counts = new ConcurrentHashMap<>();

    TimeAtLarge(@NotNull LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * Starts counting for a fugitive who is online. Does nothing if they are already being counted,
     * so a second call cannot throw away time already run up.
     *
     * @param alreadyCountedMs what earlier sessions of this escape counted: zero for a fresh escape
     */
    void start(@NotNull UUID player, long alreadyCountedMs) {
        counts.putIfAbsent(player, new Count(Math.max(0L, alreadyCountedMs), clock.getAsLong()));
    }

    /**
     * The time counted so far, including the stretch since the last update.
     *
     * @return empty when this player is not being counted
     */
    @NotNull OptionalLong current(@NotNull UUID player) {
        Count count = counts.get(player);
        return count == null ? OptionalLong.empty() : OptionalLong.of(count.at(clock.getAsLong()));
    }

    /**
     * Brings the count up to date and returns it, so it can be saved.
     *
     * @return empty when this player is not being counted
     */
    @NotNull OptionalLong checkpoint(@NotNull UUID player) {
        long now = clock.getAsLong();
        Count count = counts.computeIfPresent(player, (_, running) -> new Count(running.at(now), now));
        return count == null ? OptionalLong.empty() : OptionalLong.of(count.countedMs());
    }

    /**
     * Stops counting: they logged off, or the escape is over.
     *
     * @return the final count, or empty when this player was not being counted
     */
    @NotNull OptionalLong stop(@NotNull UUID player) {
        Count count = counts.remove(player);
        return count == null ? OptionalLong.empty() : OptionalLong.of(count.at(clock.getAsLong()));
    }
}
