package com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayStageComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayProjectileShot;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * One re-enacted participant: the packet NPC wearing a real player's skin, driven along its
 * track. Everything it does is per-viewer packets - an actor is invisible to anyone it was not
 * spawned for.
 */
public interface ReplayActor extends ReplayStageComponent {

    /**
     * The player or entity this actor portrays - not the actor's own
     * {@link #uniqueIdentifier() component identity}. This is the identity the timeline's
     * tracks are keyed by, and the one a case names.
     */
    @NotNull UUID actorUniqueIdentifier();

    /**
     * Where the actor currently stands - the playhead's rendered position, not a keyframe's. The
     * chunk-load recovery reads this to know which actors a freshly loaded chunk carries.
     */
    @NotNull Location currentLocation();

    /**
     * The portrayed player's display name as raw text, captured when the actor was built: the
     * live display name's text - nickname included - when they were online, their profile name
     * otherwise. Text only, never a styled component: whatever colors or decorations a chat
     * plugin hung on the name stay behind, and whoever renders this binds it into their own
     * configured template. Mounting a marker as a passenger hides the vanilla name tag; this is
     * what the marker shows in its place.
     */
    @NotNull String displayNameText();

    @NotNull ReplayActorTrack track();

    /** Renders the actor to one viewer at the given pose - a mid-replay joiner's entry point. */
    void spawn(@NotNull Player viewer, @NotNull ReplayPose pose);

    void despawn(@NotNull Player viewer);

    /**
     * The per-tick move: applies the pose to every viewer, as a relative move when the delta is
     * small and honest, or a teleport when {@code teleport} says the gap must snap.
     *
     * @param guidance          the segment the playhead sits in and the authored look, each empty
     *                          when there is none; see {@link ReplayActorGuidance}
     * @param playbackDirection which way the playhead moves: a reversed replay retraces the
     *                          steps, and the actor must keep facing where it was originally
     *                          going rather than the way it is being rewound
     */
    void apply(
            @NotNull Collection<Player> viewers,
            @NotNull ReplayPose pose,
            @NotNull ReplayActorGuidance guidance,
            boolean teleport,
            @NotNull PlaybackDirection playbackDirection
    );

    /**
     * Fires a one-shot effect for every viewer. {@link ReplayKeyframeEffect#PROJECTILE_LAUNCH}
     * needs its shot and goes through {@link #playProjectileLaunch}; here it does nothing.
     */
    void playEffect(@NotNull Collection<Player> viewers, @NotNull ReplayKeyframeEffect effect);

    /** Fires the {@link ReplayKeyframeEffect#PROJECTILE_LAUNCH} effect with the shot it carries. */
    void playProjectileLaunch(@NotNull Collection<Player> viewers, @NotNull ReplayProjectileShot projectileShot);

    /**
     * Raises or lowers the held item in use - the drawn bow of a shooter taking aim. The replay
     * drives this from the timeline (true while a projectile launch of this actor's lies just
     * ahead, false once it fired); the actor sends only changes, so calling it every tick is
     * fine.
     */
    void setDrawingWeapon(@NotNull Collection<Player> viewers, boolean drawing);
}
