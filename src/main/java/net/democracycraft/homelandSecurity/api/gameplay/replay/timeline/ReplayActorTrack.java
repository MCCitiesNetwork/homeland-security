package net.democracycraft.homelandSecurity.api.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentKeys;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayScriptComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Everything one actor does over the whole timeline: an ordered list of keyframes and the pure
 * interpolation over them.
 */
public interface ReplayActorTrack extends ReplayScriptComponent {

    /**
     * Defaulted here rather than implemented per class: the answer is the same shared constant for
     * every track that will ever exist, and a default cannot be got wrong by a future
     * implementation the way a copied constructor line can.
     */
    @Override
    default @NotNull NamespacedKey getNamespaceKey() {
        return ReplayComponentKeys.ACTOR_TRACK;
    }

    @Override
    default @NotNull Component getName() {
        return ReplayComponentKeys.ACTOR_TRACK_NAME;
    }

    @Override
    default @NotNull Component getDescription() {
        return ReplayComponentKeys.ACTOR_TRACK_DESCRIPTION;
    }

    /** The real player this actor portrays - the source of its skin and name. */
    @NotNull UUID getActorUniqueIdentifier();

    /** Immutable, strictly ascending by {@link ReplayKeyframe#getTimeMs()}. */
    @NotNull List<ReplayKeyframe> getKeyframes();

    /**
     * The interpolated pose at any playhead time. A pure function of the time alone: asking for
     * the same instant gives the same pose whichever direction the playhead came from, which is
     * what makes reverse playback honest. Clamped to the first and last keyframes outside the
     * track's range.
     */
    @NotNull ReplayPose poseAt(long playheadMs);
}
