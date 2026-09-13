package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import net.democracycraft.homelandSecurity.fixtures.Players;

import java.util.Random;
import java.util.UUID;

/**
 * Snapshot builders for the intent tests and the load harness.
 * <p>
 * Every fixture stands in {@link Players#OVERWORLD} unless a test says otherwise, and every shot
 * is fired from {@link #MUZZLE_X}, eye height, along positive z, so a test reads as distances
 * rather than coordinates.
 */
final class Crowds {

    static final double MUZZLE_X = 100.0D;
    static final double MUZZLE_Y = 65.62D;
    static final double MUZZLE_Z = 100.0D;
    static final double FEET_Y = 64.0D;

    private Crowds() {
    }

    /** One player standing {@code along} blocks down range and {@code across} blocks to the side. */
    static PlayerSnapshot one(UUID who, double along, double across) {
        return PlayerSnapshot.builder(1L)
                .add(who, Players.OVERWORLD, MUZZLE_X + across, FEET_Y, MUZZLE_Z + along)
                .build();
    }

    /** A shot from the muzzle straight down range, ending {@code range} blocks away. */
    static ShotSegment downRange(UUID shooter, double range, long tick) {
        return new ShotSegment(shooter, Players.OVERWORLD, MUZZLE_X, MUZZLE_Y, MUZZLE_Z,
                MUZZLE_X, MUZZLE_Y, MUZZLE_Z + range, tick);
    }

    /**
     * A crowd scattered uniformly over a square arena, seeded so a failure reproduces. Ids are
     * minted through {@link Players#named} so they read back as names in a failure.
     */
    static PlayerSnapshot arena(int size, double side, long tick, long seed) {
        Random random = new Random(seed);
        PlayerSnapshot.Builder builder = PlayerSnapshot.builder(tick);
        for (int i = 0; i < size; i++) {
            builder.add(Players.named("crowd-" + i), Players.OVERWORLD,
                    random.nextDouble() * side, FEET_Y, random.nextDouble() * side);
        }
        return builder.build();
    }
}
