package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.jetbrains.annotations.NotNull;

/**
 * When the harm an entity deals was begun, read off the entity itself: for what was set going and
 * hurts later, its age.
 * <ul>
 *   <li>A projectile - an arrow, a trident, a thrown potion - was begun when it was fired or
 *       thrown. One a player deflected keeps its age, so it is read as begun when it was first
 *       fired, though it is the deflector's to answer for.</li>
 *   <li>Lit TNT was begun when it was lit, a lingering cloud when it was spread, a falling anvil or
 *       dripstone when it began to fall.</li>
 *   <li>Anything else - a blade, a bite, a crystal, lightning - deals its harm as it lands.</li>
 * </ul>
 */
final class HarmBegun {

    private HarmBegun() {
    }

    /** The tick the harm this entity deals now was begun on. */
    static long at(@NotNull Entity dealtBy, long now) {
        boolean setGoing = dealtBy instanceof Projectile || dealtBy instanceof TNTPrimed
                || dealtBy instanceof AreaEffectCloud || dealtBy instanceof FallingBlock;
        return setGoing ? now - Math.max(0, dealtBy.getTicksLived()) : now;
    }
}
