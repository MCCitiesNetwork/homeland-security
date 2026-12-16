package com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline;

import org.jetbrains.annotations.NotNull;

/**
 * Where an actor is and what it holds at one instant - the interpolated answer a track gives for
 * any playhead time, not only at its keyframes.
 */
public interface ReplayPose {

    double x();

    double y();

    double z();

    float yaw();

    float pitch();

    /** Serialized Bukkit item stack in the main hand; empty array means an empty hand. */
    byte @NotNull [] heldItemBytes();
}
