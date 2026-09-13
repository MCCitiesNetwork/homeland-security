package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A player the shot passed close to.
 *
 * @param victim        who the shot went past
 * @param alongBlocks   how far from the muzzle the shot was when it passed them
 * @param missBlocks    how far the path was from their hitbox at its closest; zero means the path
 *                      went through the hitbox, which for a miss means the bullet stopped short
 * @param closestX      the point on the path nearest to them, which is where the miss is recorded -
 *                      next to the person it was meant for, not wherever the bullet finally landed
 */
public record NearMiss(
        @NotNull UUID victim,
        double alongBlocks,
        double missBlocks,
        double closestX,
        double closestY,
        double closestZ
) {
}
