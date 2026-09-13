package net.democracycraft.homelandSecurity.internal.gameplay.replay.actor;

import org.jetbrains.annotations.NotNull;

import java.util.OptionalDouble;

/**
 * The last-resort collision question between an interpolated pose and the movement packets: does
 * this destination stand the actor inside a wall?
 * <p>
 * Horizontal replay motion follows the recorded lerp with no pathing of its own, so a straight
 * segment between two keyframes - a corner cut, a fast run, a stretch where no path was found -
 * can pass through blocks the recorded player walked around. The actor must not follow it through;
 * {@link ReplayActorImp} holds its last applied placement instead until the pose comes out the
 * other side.
 * <p>
 * Pure by construction: blocks are reached only through the injected {@link BlockCollisionProbe},
 * so unit tests script a column and drive this with no server.
 */
public final class ActorWallGuard {

    /**
     * Answers the world-space top of the collision shape of the block at the given position, empty
     * when the block does not collide at all - or when the implementation cannot honestly read it.
     * An unloaded chunk must answer empty rather than sync-load, which lets the move through
     * unguarded: a wrong hold sticks the actor for good, a missed one costs a glitch a teleport
     * later repairs.
     */
    @FunctionalInterface
    public interface BlockCollisionProbe {
        @NotNull OptionalDouble collisionTopAt(int blockX, int blockY, int blockZ);
    }

    /**
     * On top of the caller's step allowance, a collision top must clear this much more before it
     * counts as a wall. Guards against float noise only - a surface a micro-block proud of the
     * allowance is a step, not a wall.
     * <p>
     * Deliberately not a config dial, unlike the actor's step and climb heights: this is the
     * precision of the arithmetic, not a decision about how an actor moves, and there is no value
     * of it a server could want other than "just past zero".
     */
    private static final double SURFACE_TOLERANCE_BLOCKS = 1.0E-6D;

    private ActorWallGuard() {
    }

    /**
     * Whether moving the feet to (x, feetY, z) would put the actor inside a wall: the feet block
     * or the head block collides where the body would be.
     * <p>
     * The feet check compares against the block's collision <em>top</em> rather than asking a bare
     * "collidable?", because the vertical resolver deliberately produces fractional feet inside a
     * partial block's own cell: standing on a bottom slab is feet {@code 64.5} with
     * {@code floor(64.5) == 64} - the slab's block. And the top may exceed the feet by up to
     * {@code stepUpAllowanceBlocks} - vanilla's auto-step height, from config - because walking
     * onto a slab or a carpet from the ground is a step the vertical resolver renders, not a
     * collision: calling every ankle-high rise a wall was how actors froze at the first carpet
     * of a rug and held at slab paths as if they were fences. A full cube still rises a whole
     * block past feet at its base, and a fence a block and a half: walls stay walls. The head
     * block needs no such nuance: the body always spans from where that block begins, so any
     * collision there is a genuine overlap.
     */
    public static boolean destinationBlocked(
            double x,
            double feetY,
            double z,
            double stepUpAllowanceBlocks,
            @NotNull BlockCollisionProbe probe
    ) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        int feetBlockY = (int) Math.floor(feetY);

        OptionalDouble feetCollisionTop = probe.collisionTopAt(blockX, feetBlockY, blockZ);
        if (feetCollisionTop.isPresent()
                && feetCollisionTop.getAsDouble() > feetY + stepUpAllowanceBlocks + SURFACE_TOLERANCE_BLOCKS) {
            return true;
        }
        // floor(feetY + 1.0) is always feetBlockY + 1, so the head block is read directly.
        return probe.collisionTopAt(blockX, feetBlockY + 1, blockZ).isPresent();
    }
}
