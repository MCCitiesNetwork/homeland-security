package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Which life each player is living, numbered by how many times they have died since the server
 * started: 0 until their first death, 1 after it, and so on. A hit stores the life of each side, so a
 * rule compares those numbers and never counts deaths in a fight.
 * <p>
 * The number of each player who has died is kept for as long as the server runs, and never goes
 * down: one entry per player who has died since it started, holding how many times. A restart starts
 * it again at 0. That is safe, because a fight never outlives a restart and numbers are only ever
 * compared inside one fight.
 * <p>
 * When each player died within the {@link #HORIZON} is kept as well, in server ticks and on the wall
 * clock, to tell which life harm that lands now was begun in: a burn somebody lit, an arrow they
 * loosed, a cloud they spread can still hurt somebody after they have died. A death older than the
 * horizon is not counted and is let go as deaths are noted, so no harm is written as of a life more
 * than the horizon after the death that ended it; nothing burns or flies that long. A fight relies on
 * that to let go of what nothing can be written about any more.
 * <p>
 * Only the main thread reads or writes it.
 */
public final class PlayerLives {

    /**
     * How long after a death harm can still be written as of the life it ended: harm begun before it
     * and landing later, a pet's bite or a blow on it while its owner is still dead.
     */
    public static final @NotNull Duration HORIZON = Duration.ofHours(1);

    private final @NotNull LongSupplier wallClock;
    private final @NotNull Map<UUID, Integer> deaths = new HashMap<>();
    private final @NotNull Map<UUID, Deque<Death>> recentDeaths = new HashMap<>();

    /** Reads the wall clock as {@link System#currentTimeMillis}. */
    public PlayerLives() {
        this(System::currentTimeMillis);
    }

    /** @param wallClock the wall clock, in epoch milliseconds, that the {@link #HORIZON} is measured on */
    public PlayerLives(@NotNull LongSupplier wallClock) {
        this.wallClock = Objects.requireNonNull(wallClock, "wallClock");
    }

    /** A player died on this tick: from now on they are in their next life. */
    public void died(@NotNull UUID player, long tick) {
        Objects.requireNonNull(player, "player");
        long now = wallClock.getAsLong();
        recentDeaths.values().forEach(died -> died.removeIf(death -> !death.isWithinTheHorizon(now)));
        recentDeaths.values().removeIf(Deque::isEmpty);
        recentDeaths.computeIfAbsent(player, _ -> new ArrayDeque<>()).addLast(new Death(tick, now));
        deaths.merge(player, 1, Integer::sum);
    }

    /** The life this player is living now, or is about to come back to while they are dead. */
    public int life(@NotNull UUID player) {
        return deaths.getOrDefault(player, 0);
    }

    /**
     * The life of the player harm was begun in, for harm that lands now. It is the life they are in
     * now, less every death within the horizon from the tick the harm was begun to the tick it lands.
     * A death on the very tick the harm was begun came after it: a dead player begins nothing, and
     * nobody comes back on the tick they died, so a Fire Aspect blow, an arrow or lit TNT whose author
     * dies later that tick is of the life that ended. Somebody who died on the tick it lands is dead as
     * it lands, so harm of theirs written after their death on that tick - a blow of a body killed
     * this tick, landing after it - is of the life that just ended too.
     *
     * @param begunTick when the harm was begun: the swing, the shot, the lit fuse, the fire set
     * @param landsTick when it lands, which is now
     */
    public int lifeBegun(@NotNull UUID player, long begunTick, long landsTick) {
        int now = life(player);
        int begun = now - deathsBetween(player, begunTick, landsTick);
        return diedOn(player, landsTick) ? Math.min(begun, now - 1) : begun;
    }

    /**
     * The life a hit that landed on this tick landed on: the life they were living then, or the one
     * that ended when they died on that tick. For a hit read now that is the life they are living, or
     * the one that just ended; for one read later, as a missed shot judged off the main thread is,
     * every death since is taken off as well, within the horizon.
     *
     * @param tick when it landed, now or before
     */
    public int lifeStruck(@NotNull UUID player, long tick) {
        return life(player) - deathsBetween(player, tick, Long.MAX_VALUE);
    }

    /**
     * The life a pet acts and is struck for while its owner is dead: the life that ended, within the
     * horizon of the death that ended it. Past the horizon nothing is written as of that life, and the
     * pet's fight is taken as of the life its owner will come back to. 0 for somebody who has not died
     * since the start.
     */
    public int lifeWhileDead(@NotNull UUID player) {
        Deque<Death> died = recentDeaths.get(player);
        boolean recently = died != null && !died.isEmpty() && died.getLast().isWithinTheHorizon(wallClock.getAsLong());
        return recently ? life(player) - 1 : life(player);
    }

    /** How many times this player died, within the horizon, from {@code begunTick} to {@code landsTick}. */
    int deathsBetween(@NotNull UUID player, long begunTick, long landsTick) {
        Deque<Death> died = recentDeaths.get(player);
        if (died == null) {
            return 0;
        }
        long now = wallClock.getAsLong();
        return (int) died.stream()
                .filter(death -> death.tick() >= begunTick && death.tick() <= landsTick && death.isWithinTheHorizon(now))
                .count();
    }

    private boolean diedOn(@NotNull UUID player, long tick) {
        Deque<Death> died = recentDeaths.get(player);
        return died != null && !died.isEmpty() && died.getLast().tick() == tick;
    }

    /** How many deaths are kept for the horizon, for a test of the bound. */
    int kept() {
        return recentDeaths.values().stream().mapToInt(Deque::size).sum();
    }

    /** A death, on the server's ticks and on the wall clock. */
    private record Death(long tick, long atEpochMs) {

        boolean isWithinTheHorizon(long now) {
            return now - atEpochMs <= HORIZON.toMillis();
        }
    }
}
