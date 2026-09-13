package net.democracycraft.homelandSecurity.api.gameplay.replay.actor;

import net.democracycraft.homelandSecurity.api.gameplay.replay.PlaybackDirection;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayStageComponent;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayProjectileShot;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
     * {@link #getUniqueIdentifier() component identity}. This is the identity the timeline's
     * tracks are keyed by, and the one a case names.
     */
    @NotNull UUID getActorUniqueIdentifier();

    /**
     * Where the actor currently stands - the playhead's rendered position, not a keyframe's. The
     * chunk-load recovery reads this to know which actors a freshly loaded chunk carries.
     */
    @NotNull Location getCurrentLocation();

    /**
     * The portrayed player's display name as raw text, captured when the actor was built: the
     * live display name's text - nickname included - when they were online, their profile name
     * otherwise. Text only, never a styled component: whatever colors or decorations a chat
     * plugin hung on the name stay behind, and whoever renders this binds it into their own
     * configured template. Mounting a marker as a passenger hides the vanilla name tag; this is
     * what the marker shows in its place.
     */
    @NotNull String getDisplayNameText();

    @NotNull ReplayActorTrack getTrack();

    /** Renders the actor to one viewer at the given pose - a mid-replay joiner's entry point. */
    void spawn(@NotNull Player viewer, @NotNull ReplayPose pose);

    void despawn(@NotNull Player viewer);

    /**
     * The per-tick move: applies the pose to every viewer, as a relative move when the delta is
     * small and honest, or a teleport when {@code teleport} says the gap must snap.
     *
     * @param navigationContext      the keyframe segment the playhead sits in, or null when there
     *                               is none (a single-keyframe track, a scrub). With a segment the
     *                               actor walks the routed way between its keyframes - around
     *                               walls, through doors, like a mob - and only falls back to the
     *                               pose's straight line while no route is known
     * @param authoredFacingKeyframe the effect keyframe whose authored yaw and pitch override the
     *                               actor's travel-derived look - the replay passes it while the
     *                               playhead sits within the facing window of one of this actor's
     *                               effect keyframes, because that look faces the victim or
     *                               attacker by construction; null the rest of the time
     * @param playbackDirection      which way the playhead moves: a reversed replay retraces the
     *                               steps, and the actor must keep facing where it was originally
     *                               going rather than the way it is being rewound
     */
    void apply(
            @NotNull Collection<Player> viewers,
            @NotNull ReplayPose pose,
            @Nullable ReplayNavigationContext navigationContext,
            boolean teleport,
            @Nullable ReplayKeyframe authoredFacingKeyframe,
            @NotNull PlaybackDirection playbackDirection
    );

    /**
     * Fires a one-shot effect for every viewer. {@code projectileShot} accompanies exactly
     * {@link ReplayKeyframeEffect#PROJECTILE_LAUNCH}.
     */
    void playEffect(
            @NotNull Collection<Player> viewers,
            @NotNull ReplayKeyframeEffect effect,
            @Nullable ReplayProjectileShot projectileShot
    );

    /**
     * Raises or lowers the held item in use - the drawn bow of a shooter taking aim. The replay
     * drives this from the timeline (true while a projectile launch of this actor's lies just
     * ahead, false once it fired); the actor sends only changes, so calling it every tick is
     * fine.
     */
    void setDrawingWeapon(@NotNull Collection<Player> viewers, boolean drawing);
}
