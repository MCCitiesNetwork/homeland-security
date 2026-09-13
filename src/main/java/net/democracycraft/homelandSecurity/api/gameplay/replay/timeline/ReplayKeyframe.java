package net.democracycraft.homelandSecurity.api.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentKeys;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayScriptComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * One authored instant on an actor's track: a position, a look, a held item, and the one-shot
 * effects that fire when the playhead crosses it.
 * <p>
 * Between two keyframes the pose is interpolated - unless the later one is a
 * {@link #isTeleportArrival() teleport arrival}, in which case the actor holds the earlier pose
 * and snaps, because the implied movement speed was beyond what walking can honestly show.
 */
public interface ReplayKeyframe extends ReplayScriptComponent {

    /**
     * Defaulted here rather than implemented per class, and answered from a shared constant: a
     * timeline holds thousands of keyframes, and a key or a name built per keyframe would be the
     * one allocation this whole taxonomy exists to avoid.
     */
    @Override
    default @NotNull NamespacedKey getNamespaceKey() {
        return ReplayComponentKeys.KEYFRAME;
    }

    @Override
    default @NotNull Component getName() {
        return ReplayComponentKeys.KEYFRAME_NAME;
    }

    @Override
    default @NotNull Component getDescription() {
        return ReplayComponentKeys.KEYFRAME_DESCRIPTION;
    }

    /** Milliseconds from the start of the timeline. */
    long getTimeMs();

    double getX();

    double getY();

    double getZ();

    float getYaw();

    float getPitch();

    /** Serialized Bukkit item stack in the main hand; empty array means an empty hand. */
    byte @NotNull [] getHeldItemBytes();

    /** When true, the actor snaps into this keyframe instead of walking towards it. */
    boolean isTeleportArrival();

    @NotNull Set<ReplayKeyframeEffect> getEffects();

    /** Present exactly when {@link ReplayKeyframeEffect#PROJECTILE_LAUNCH} is among the effects. */
    @Nullable ReplayProjectileShot getProjectileShot();
}
