package com.minecraftcitiesnetwork.homelandsecurity.replay.camera;

import org.jetbrains.annotations.NotNull;

/**
 * The camera's permission nodes, as the literal strings the checks and the command tree use.
 * <p>
 * Deliberately not in {@code HomelandSecurityPermission}: that enum is {@code api/} - the surface
 * other plugins compile against - and the camera seat is runtime policy, not contract. Declaring
 * the strings once here keeps every check and {@code paper-plugin.yml} naming the same node, which
 * is exactly what {@code ConventionTest} audits.
 */
public final class ReplayCameraPermissions {

    /** Gates being seated behind the camera at all - the automatic seat on joining a replay. */
    public static final @NotNull String CAMERA = "homelandsecurity.replay.camera";

    /** Gates {@code /hs replay freecam} and {@code /hs replay lockcam}. */
    public static final @NotNull String FREECAM = "homelandsecurity.replay.camera.free";

    /** Gates {@code /hs replay spectate}. */
    public static final @NotNull String SPECTATE = "homelandsecurity.replay.camera.spectate";

    private ReplayCameraPermissions() {
    }
}
