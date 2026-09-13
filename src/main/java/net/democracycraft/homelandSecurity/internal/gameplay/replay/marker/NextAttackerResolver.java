package net.democracycraft.homelandSecurity.internal.gameplay.replay.marker;

import net.democracycraft.homelandSecurity.api.gameplay.replay.PlaybackDirection;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Answers, for any playhead position, who throws the next attack - the actor whose 'Next to
 * attack' line should be showing. Pure over a list built once at construction, so a replay pays
 * one timeline scan up front and a binary search per render tick.
 * <p>
 * "Next" is direction-aware: ahead means a strictly greater time going forward and a strictly
 * smaller one going backward, because a reversed replay retraces the fight and the attack the
 * viewer is about to see is the one the playhead is backing into. Strictly, in both directions:
 * an attack exactly at the playhead is firing right now, not next.
 * <p>
 * Every actor's attacks count, the victim's included - a victim who fought back is about to
 * attack like anyone else, and their label should say so.
 * <p>
 * It answers the other end of the same question too: {@link #lastAttackTimeMs(UUID)}, the instant
 * an actor stops having anything left to do, which is what the 'No more actions' line is decided
 * against.
 */
public final class NextAttackerResolver {

    /** One recorded attack: when it happens on the replay clock, and who throws it. */
    public record AttackMoment(long timeMs, @NotNull UUID actorUniqueIdentifier) {

        public AttackMoment {
            Objects.requireNonNull(actorUniqueIdentifier, "actorUniqueIdentifier");
        }
    }

    private final @NotNull List<AttackMoment> momentsAscending;

    /**
     * Each actor's last attack instant. Prebuilt with the sorted list rather than searched per
     * call: the replay asks this of every actor on every render tick, and the answer is fixed for
     * a replay's whole life.
     */
    private final @NotNull Map<UUID, Long> lastAttackTimeMsByActorUniqueIdentifier;

    /** The given moments, sorted here - callers owe no ordering. */
    public NextAttackerResolver(@NotNull List<AttackMoment> attackMoments) {
        List<AttackMoment> sorted = new ArrayList<>(attackMoments);
        sorted.sort(Comparator.comparingLong(AttackMoment::timeMs));
        this.momentsAscending = List.copyOf(sorted);

        Map<UUID, Long> lastAttackTimes = new HashMap<>();
        for (AttackMoment moment : this.momentsAscending) {
            // Ascending order, so every later moment for an actor overwrites the earlier one and
            // what remains is the last. Merge on the maximum anyway - the invariant is the sort's,
            // and a silent dependency on it would be one refactor away from reading the first.
            lastAttackTimes.merge(moment.actorUniqueIdentifier(), moment.timeMs(), Math::max);
        }
        this.lastAttackTimeMsByActorUniqueIdentifier = Map.copyOf(lastAttackTimes);
    }

    /**
     * The attack moments of a whole timeline: every {@link ReplayKeyframeEffect#SWING} and
     * {@link ReplayKeyframeEffect#PROJECTILE_LAUNCH} keyframe of every track. Those two are the
     * effects that mean "this actor strikes"; HURT and DEATH are things that happen <em>to</em>
     * an actor.
     */
    public static @NotNull NextAttackerResolver fromTimeline(@NotNull ReplayTimeline timeline) {
        List<AttackMoment> attackMoments = new ArrayList<>();
        for (ReplayActorTrack track : timeline.getTracks()) {
            for (ReplayKeyframe keyframe : track.getKeyframes()) {
                if (keyframe.getEffects().contains(ReplayKeyframeEffect.SWING)
                        || keyframe.getEffects().contains(ReplayKeyframeEffect.PROJECTILE_LAUNCH)) {
                    attackMoments.add(new AttackMoment(keyframe.getTimeMs(), track.getActorUniqueIdentifier()));
                }
            }
        }
        return new NextAttackerResolver(attackMoments);
    }

    /**
     * The actor of the nearest attack strictly ahead of the playhead in the given direction, or
     * null when nothing lies ahead - after the last swing going forward, before the first going
     * backward, or in a fight with no attacks at all.
     */
    public @Nullable UUID nextAttacker(long playheadMs, @NotNull PlaybackDirection direction) {
        if (direction == PlaybackDirection.FORWARD) {
            int index = firstIndexStrictlyAfter(playheadMs);
            return index < momentsAscending.size() ? momentsAscending.get(index).actorUniqueIdentifier() : null;
        }
        int index = firstIndexAtOrAfter(playheadMs) - 1;
        return index >= 0 ? momentsAscending.get(index).actorUniqueIdentifier() : null;
    }

    /**
     * When the given actor throws its last attack, or empty when it throws none at all.
     * <p>
     * This is what 'no more actions' is decided against. An attack moves exactly the two who threw
     * and took it, so past its own last attack an actor only ever moves again as somebody else's
     * victim - and once the playhead is past every attack it appears in, it stays where it stopped
     * for good. An actor with no attacks of its own answers empty, because nothing here can tell
     * whether it is finished: it may still be attacked, which is the only way it moves.
     */
    public @NotNull OptionalLong lastAttackTimeMs(@NotNull UUID actorUniqueIdentifier) {
        Objects.requireNonNull(actorUniqueIdentifier, "actorUniqueIdentifier");
        Long lastAttackTimeMs = lastAttackTimeMsByActorUniqueIdentifier.get(actorUniqueIdentifier);
        return lastAttackTimeMs == null ? OptionalLong.empty() : OptionalLong.of(lastAttackTimeMs);
    }

    /** Lower bound with {@code >}: the first index whose time is strictly after the playhead. */
    private int firstIndexStrictlyAfter(long playheadMs) {
        int low = 0;
        int high = momentsAscending.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (momentsAscending.get(mid).timeMs() <= playheadMs) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    /** Lower bound with {@code >=}: the first index whose time is at or after the playhead. */
    private int firstIndexAtOrAfter(long playheadMs) {
        int low = 0;
        int high = momentsAscending.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (momentsAscending.get(mid).timeMs() < playheadMs) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
