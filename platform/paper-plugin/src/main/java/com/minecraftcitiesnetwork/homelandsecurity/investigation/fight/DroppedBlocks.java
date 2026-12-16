package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Who made a block fall: placed an anvil or a dripstone in the air, or broke what held one up.
 * <p>
 * A block made to fall starts falling a few ticks after what made it, in the same column. So each
 * column a player touched is noted for those few ticks, and a block that starts to fall there in
 * that time is theirs. One that falls later, or where nobody touched, is nobody's: a piston,
 * redstone or an explosion dropped it, or somebody else removed what held it long after.
 */
public final class DroppedBlocks {

    /** A block made to fall starts falling a couple of ticks after what made it. */
    static final long FALLS_WITHIN_TICKS = 5L;

    /**
     * Enough columns for a busy tick. Once this many are noted, those older than a fall are dropped
     * as new ones are noted; a burst of more than this many in a few ticks holds them all until it
     * ends, and the next column noted after it lets them go.
     */
    static final int MOST_COLUMNS = 256;

    private final @NotNull LongSupplier currentTick;
    private final @NotNull Map<Column, Touched> touched = new HashMap<>();

    /** A column of blocks, which is what falls together. */
    private record Column(@NotNull UUID world, int x, int z) {
    }

    private record Touched(@NotNull UUID player, long tick) {
    }

    public DroppedBlocks(@NotNull LongSupplier currentTick) {
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
    }

    /** A player has just done something that may make a block in this column fall. */
    void touched(@NotNull UUID world, int x, int z, @NotNull UUID player) {
        long tick = currentTick.getAsLong();
        if (touched.size() >= MOST_COLUMNS) {
            touched.values().removeIf(old -> tick - old.tick() > FALLS_WITHIN_TICKS);
        }
        touched.put(new Column(world, x, z), new Touched(Objects.requireNonNull(player, "player"), tick));
    }

    /** Whoever made a block that has just started to fall in this column fall, or nobody. */
    @NotNull Optional<UUID> droppedBy(@NotNull UUID world, int x, int z) {
        Touched by = touched.get(new Column(world, x, z));
        if (by == null || currentTick.getAsLong() - by.tick() > FALLS_WITHIN_TICKS) {
            return Optional.empty();
        }
        return Optional.of(by.player());
    }

    /** How many columns are noted, for a test of the bound. */
    int noted() {
        return touched.size();
    }
}
