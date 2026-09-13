package net.democracycraft.homelandSecurity.api.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentKeys;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayScriptComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/**
 * The data behind a {@link ReplayKeyframeEffect#PROJECTILE_LAUNCH}: what flies, where it is
 * aimed, and how long the flight takes. The launch point is the keyframe's own position.
 */
public interface ReplayProjectileShot extends ReplayScriptComponent {

    /**
     * Defaulted here rather than implemented per class: the answer is the same shared constant for
     * every shot that will ever exist, and a default cannot be got wrong by a future
     * implementation the way a copied constructor line can.
     */
    @Override
    default @NotNull NamespacedKey getNamespaceKey() {
        return ReplayComponentKeys.PROJECTILE_SHOT;
    }

    @Override
    default @NotNull Component getName() {
        return ReplayComponentKeys.PROJECTILE_SHOT_NAME;
    }

    @Override
    default @NotNull Component getDescription() {
        return ReplayComponentKeys.PROJECTILE_SHOT_DESCRIPTION;
    }

    /** Serialized Bukkit item stack of the recorded projectile; empty array when unknown. */
    byte @NotNull [] getProjectileBytes();

    double getTargetX();

    double getTargetY();

    double getTargetZ();

    /** Flight duration in ticks, derived from the reconstructed distance and configured speed. */
    int getFlightTicks();

    /**
     * Whether the weapon was a gun. A bullet is not an item and flies too fast for an entity to
     * show, so a firearm shot renders as a tracer rather than a spawned projectile. Defaulted so
     * every shot that predates guns is an arrow.
     */
    default boolean isFirearm() {
        return false;
    }
}
