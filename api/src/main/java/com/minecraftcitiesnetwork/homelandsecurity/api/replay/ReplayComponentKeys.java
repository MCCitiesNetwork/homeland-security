package com.minecraftcitiesnetwork.homelandsecurity.api.replay;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/**
 * The kinds a replay component can be, as shared constants.
 * <p>
 * Script components exist in their thousands - a timeline's keyframes - so their kind, name and
 * description are looked up here rather than built per instance. A keyframe that allocated a
 * {@link NamespacedKey} and two {@link Component}s to say "I am a keyframe" would be paying for an
 * abstraction it does not use.
 * <p>
 * Stage components are few and long-lived, so they are free to build their own from the plugin
 * instance; the constants here are what the script side answers with.
 */
public final class ReplayComponentKeys {

    private static final @NotNull String NAMESPACE = "homelandsecurity";

    public static final @NotNull NamespacedKey TIMELINE = key("replay_timeline");
    public static final @NotNull NamespacedKey ACTOR_TRACK = key("replay_actor_track");
    public static final @NotNull NamespacedKey KEYFRAME = key("replay_keyframe");
    public static final @NotNull NamespacedKey PROJECTILE_SHOT = key("replay_projectile_shot");

    public static final @NotNull Component TIMELINE_NAME = Component.text("Replay timeline");
    public static final @NotNull Component TIMELINE_DESCRIPTION =
            Component.text("The whole script of a replay: one track per actor over a shared clock.");

    public static final @NotNull Component ACTOR_TRACK_NAME = Component.text("Replay actor track");
    public static final @NotNull Component ACTOR_TRACK_DESCRIPTION =
            Component.text("Everything one actor does over the replay, as an ordered list of moments.");

    public static final @NotNull Component KEYFRAME_NAME = Component.text("Replay keyframe");
    public static final @NotNull Component KEYFRAME_DESCRIPTION =
            Component.text("One authored moment: where an actor stood, what it held, what it did.");

    public static final @NotNull Component PROJECTILE_SHOT_NAME = Component.text("Replay projectile shot");
    public static final @NotNull Component PROJECTILE_SHOT_DESCRIPTION =
            Component.text("A reconstructed shot: what flew, where it was aimed, how long it took.");

    public static final @NotNull NamespacedKey CAMERA_PATH = key("replay_camera_path");
    public static final @NotNull Component CAMERA_PATH_NAME = Component.text("Replay camera path");
    public static final @NotNull Component CAMERA_PATH_DESCRIPTION =
            Component.text("The precalculated camera ride: every shot of the replay, in order, over its clock.");
    // CameraFrame is a script component but deliberately has no NAME/DESCRIPTION constants here:
    // a path holds a modest roll of frames and each one describes its own moment - who is being
    // watched and from where - which is the point of having frames at all.
    public static final @NotNull NamespacedKey CAMERA_FRAME = key("replay_camera_frame");

    private ReplayComponentKeys() {
    }

    /**
     * The string form on purpose: these are constants initialised before any plugin instance
     * exists, and the plugin-taking constructor would need one.
     */
    private static @NotNull NamespacedKey key(@NotNull String value) {
        NamespacedKey namespacedKey = NamespacedKey.fromString(NAMESPACE + ":" + value);
        if (namespacedKey == null) {
            throw new IllegalStateException("Malformed replay component key: " + value);
        }
        return namespacedKey;
    }
}
