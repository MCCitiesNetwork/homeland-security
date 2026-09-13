package net.democracycraft.homelandSecurity.internal.gameplay.replay.actor;

/**
 * The direction an actor is rendered looking this tick - body and head together, in Minecraft
 * degrees (yaw 0 is south, positive pitch looks down).
 */
public record ReplayFacing(float yawDegrees, float pitchDegrees) {
}
