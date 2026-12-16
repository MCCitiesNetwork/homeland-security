package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraPose;

/**
 * Immutable implementation of {@link CameraPose}: the interpolated answer {@link CameraPathImp}
 * gives for one playhead time. A record because that is all it is - five numbers with names.
 */
record CameraPoseImp(double x, double y, double z, float yaw, float pitch) implements CameraPose {
}
