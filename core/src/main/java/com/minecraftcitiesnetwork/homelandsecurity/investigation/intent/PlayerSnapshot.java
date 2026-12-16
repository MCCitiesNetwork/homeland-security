package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Where every player who could be drawn into a fight was standing at one tick.
 * <p>
 * Taken on the main thread as a straight copy and then read from the intent worker, which is the
 * only way the worker can know where anyone is: entities are not safe to read off the main thread.
 * Parallel primitive arrays rather than a list of objects so the copy is a few microseconds and
 * the worker's inner loop touches nothing but doubles. Immutable once built, so a snapshot can be
 * published through a single volatile reference and read by any number of evaluations at once.
 * <p>
 * Whoever builds it applies the participant rules - a player who is not a valid fight participant
 * is left out here, not filtered later, so the worker never has to ask a question that needs the
 * server.
 */
public final class PlayerSnapshot {

    /** Nobody anywhere, for before the first tick task has run. */
    public static final @NotNull PlayerSnapshot EMPTY = new PlayerSnapshot(0L, new UUID[0], new UUID[0], new double[0], new double[0], new double[0]);

    private final long tick;
    private final UUID @NotNull [] ids;
    private final UUID @NotNull [] worlds;
    private final double @NotNull [] xs;
    private final double @NotNull [] ys;
    private final double @NotNull [] zs;

    private PlayerSnapshot(long tick, UUID @NotNull [] ids, UUID @NotNull [] worlds, double @NotNull [] xs, double @NotNull [] ys, double @NotNull [] zs) {
        this.tick = tick;
        this.ids = ids;
        this.worlds = worlds;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
    }

    public static @NotNull Builder builder(long tick) {
        return new Builder(tick);
    }

    /** The tick this was taken on. A shot is judged against the newest snapshot, which is at most one tick stale. */
    public long tick() {
        return tick;
    }

    public int size() {
        return ids.length;
    }

    public @NotNull UUID id(int index) {
        return ids[index];
    }

    public @NotNull UUID world(int index) {
        return worlds[index];
    }

    /** Feet position, as the entity reports its location. */
    public double x(int index) {
        return xs[index];
    }

    public double y(int index) {
        return ys[index];
    }

    public double z(int index) {
        return zs[index];
    }

    @Override
    public String toString() {
        return "PlayerSnapshot[tick=" + tick + ", players=" + ids.length + "]";
    }

    public static final class Builder {

        private final long tick;
        private final @NotNull List<UUID> ids = new ArrayList<>();
        private final @NotNull List<UUID> worlds = new ArrayList<>();
        private double @NotNull [] xs = new double[16];
        private double @NotNull [] ys = new double[16];
        private double @NotNull [] zs = new double[16];

        private Builder(long tick) {
            this.tick = tick;
        }

        public @NotNull Builder add(@NotNull UUID id, @NotNull UUID world, double x, double y, double z) {
            int index = ids.size();
            if (index == xs.length) {
                int grown = xs.length * 2;
                xs = Arrays.copyOf(xs, grown);
                ys = Arrays.copyOf(ys, grown);
                zs = Arrays.copyOf(zs, grown);
            }
            ids.add(id);
            worlds.add(world);
            xs[index] = x;
            ys[index] = y;
            zs[index] = z;
            return this;
        }

        public @NotNull PlayerSnapshot build() {
            int size = ids.size();
            return new PlayerSnapshot(
                    tick,
                    ids.toArray(new UUID[0]),
                    worlds.toArray(new UUID[0]),
                    Arrays.copyOf(xs, size),
                    Arrays.copyOf(ys, size),
                    Arrays.copyOf(zs, size)
            );
        }
    }
}
