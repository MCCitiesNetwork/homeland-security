package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path.CameraShotComposer.Shot;
import com.minecraftcitiesnetwork.homelandsecurity.replay.marker.NextAttackerResolver;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The first phase of a plan: the ideal ride, before the world has said a word. One
 * {@link CameraSample} per configured interval across the whole clock - plus one at zero and one
 * at the end - each composed by the line rule and already smoothed across every target change.
 * <p>
 * The smoothing is the point of doing this as one pass instead of per-moment lookups. The watched
 * target changes at hard instants - an attack fires and the next attacker is somebody else, the
 * victim falls - and the composed shot for the new target can stand on the other side of the
 * scene. So each change opens a transition window: inside it the authored shot is a blend, gliding
 * from where the old target's shot would be right now to where the new target's is, on a smoothstep
 * so both ends land gently. Changes that arrive before the previous glide finishes chain - each
 * blend layers on the still-moving result of the one before, so even a flurry of handoffs never
 * snaps.
 * <p>
 * When there is no next attacker - after the last swing, or a fight with none - the shot watches
 * the victim from wherever the previous shot left the camera: the bearing is read off the chain at
 * the moment of the change and held, so running out of targets turns nothing. Past the death
 * moment the same held shot watches the death site, drifting slowly outward when the config asks
 * for a pull-back ending.
 */
final class CameraShotList {

    /** A shot as a function of time - one watched target's ideal framing, evaluable anywhere. */
    private interface DesiredShot {
        @NotNull Shot at(long timeMs);
    }

    /** One target change: when it happens, what the new shot is, and who it is about. */
    private record Handoff(long timeMs, @NotNull DesiredShot shot, @NotNull UUID watchedActor,
                           @NotNull CameraSample.Kind kind) {
    }

    private CameraShotList() {
    }

    /**
     * The ideal ride for this timeline.
     *
     * @param timeline      the script being filmed
     * @param victimTrack   the track carrying the death - the shot anchor throughout
     * @param deathMomentMs when the victim falls, already clamped into the playable range
     * @param config        the framing dials, read once for the whole plan
     */
    static @NotNull List<CameraSample> compose(
            @NotNull ReplayTimeline timeline,
            @NotNull ReplayActorTrack victimTrack,
            long deathMomentMs,
            @NotNull CameraPathSettings config
    ) {
        NextAttackerResolver resolver = NextAttackerResolver.fromTimeline(timeline);
        long durationMs = Math.max(0L, timeline.durationMs());
        long transitionMs = Math.max(1L, Math.round(config.transitionSeconds() * 1_000.0D));
        UUID victimId = victimTrack.actorUniqueIdentifier();
        VictimStrikes victimStrikes = VictimStrikes.of(timeline, victimId, config.victimAttackPairingWindowMillis());

        // The opening shot: whoever attacks first - an attack at the very first instant included,
        // hence the query from just before zero - or the victim when nobody ever does.
        List<Handoff> handoffs = new ArrayList<>();
        Optional<UUID> openingTarget = deathMomentMs <= 0L
                ? Optional.empty()
                : resolver.nextAttacker(-1L, PlaybackDirection.FORWARD);
        DesiredShot opening;
        UUID openingWatched;
        CameraSample.Kind openingKind;
        Optional<UUID> openingStruck = openingTarget
                .filter(victimId::equals)
                .flatMap(_ -> victimStrikes.struckAfter(-1L))
                .filter(struck -> timeline.getTrack(struck).isPresent());
        if (deathMomentMs <= 0L) {
            opening = deathShot(victimTrack, CameraShotComposer.behindFacingBearing(victimTrack.poseAt(0L)),
                    deathMomentMs, durationMs, config);
            openingWatched = victimId;
            openingKind = CameraSample.Kind.DEATH;
        } else if (openingStruck.isPresent()) {
            // The victim strikes first: the same line rule, aimed the other way - camera behind the
            // striking victim, watching whoever is about to be struck.
            opening = attackerShot(victimTrack, timeline.getTrack(openingStruck.orElseThrow()).orElseThrow(), config);
            openingWatched = openingStruck.orElseThrow();
            openingKind = CameraSample.Kind.TARGET;
        } else if (isVictimShot(openingTarget, victimId, timeline)) {
            opening = victimShot(victimTrack, CameraShotComposer.behindFacingBearing(victimTrack.poseAt(0L)), config);
            openingWatched = victimId;
            openingKind = CameraSample.Kind.VICTIM;
        } else {
            opening = attackerShot(victimTrack, timeline.getTrack(openingTarget.orElseThrow()).orElseThrow(), config);
            openingWatched = openingTarget.orElseThrow();
            openingKind = CameraSample.Kind.ATTACKER;
        }
        UUID currentWatched = openingWatched;
        CameraSample.Kind currentKind = openingKind;

        // A handoff per attack instant whose next attacker differs from the current target, up to
        // the death. Two swings in a row by the same actor open no window - there is nothing to
        // glide to - and everything at or past the death moment belongs to the death shot below.
        for (long attackTimeMs : attackTimesAscending(timeline)) {
            if (attackTimeMs >= deathMomentMs) {
                break;
            }
            Optional<UUID> target = resolver.nextAttacker(attackTimeMs, PlaybackDirection.FORWARD);

            // The victim striking next is framed by the same rule as being struck: victim in the
            // middle, camera behind them, eyes on the other end of the exchange. Only when the
            // strike hits nobody the timeline can show - a miss, an actor with no track - does the
            // shot fall back to holding on the victim.
            Optional<UUID> struck = target
                    .filter(victimId::equals)
                    .flatMap(_ -> victimStrikes.struckAfter(attackTimeMs))
                    .filter(actor -> timeline.getTrack(actor).isPresent());

            boolean victimShot = struck.isEmpty() && isVictimShot(target, victimId, timeline);
            UUID watched = struck.orElseGet(() -> victimShot ? victimId : target.orElseThrow());
            CameraSample.Kind kind = struck.isPresent()
                    ? CameraSample.Kind.TARGET
                    : (victimShot ? CameraSample.Kind.VICTIM : CameraSample.Kind.ATTACKER);
            if (kind == currentKind && watched.equals(currentWatched)) {
                continue;
            }
            DesiredShot shot = victimShot
                    ? victimShot(victimTrack,
                    heldBearing(victimTrack, attackTimeMs, opening, handoffs, transitionMs), config)
                    : attackerShot(victimTrack, timeline.getTrack(watched).orElseThrow(), config);
            handoffs.add(new Handoff(attackTimeMs, shot, watched, kind));
            currentWatched = watched;
            currentKind = kind;
        }

        // The death is a handoff like any other: the glide into the final shot starts at the death
        // moment and lands on the held view of the death site.
        if (deathMomentMs > 0L) {
            handoffs.add(new Handoff(
                    deathMomentMs,
                    deathShot(victimTrack,
                            heldBearing(victimTrack, deathMomentMs, opening, handoffs, transitionMs),
                            deathMomentMs, durationMs, config),
                    victimId,
                    CameraSample.Kind.DEATH));
        }

        List<CameraSample> samples = new ArrayList<>();
        for (long timeMs : sampleTimes(durationMs, config.frameIntervalMillis())) {
            Shot desired = chainAt(timeMs, opening, handoffs, transitionMs);
            Optional<Handoff> latest = lastHandoffAtOrBefore(timeMs, handoffs);
            UUID watched = latest.map(Handoff::watchedActor).orElse(openingWatched);
            CameraSample.Kind kind = latest.map(Handoff::kind).orElse(openingKind);
            samples.add(new CameraSample(timeMs, desired.cameraPosition(), desired.focus(), Optional.of(watched), kind, false));
        }
        return samples;
    }

    /** The last handoff at or before the instant, in the order given; empty when the opening still stands. */
    private static @NotNull Optional<Handoff> lastHandoffAtOrBefore(long timeMs, @NotNull List<Handoff> handoffs) {
        return handoffs.stream().takeWhile(handoff -> handoff.timeMs() <= timeMs).reduce((earlier, later) -> later);
    }

    /** Every configured interval from zero, and always the final instant, strictly ascending. */
    private static @NotNull List<Long> sampleTimes(long durationMs, int intervalMs) {
        List<Long> times = new ArrayList<>();
        for (long timeMs = 0L; timeMs < durationMs; timeMs += intervalMs) {
            times.add(timeMs);
        }
        times.add(durationMs);
        return times;
    }

    /**
     * A target that cannot be framed as an attacker: nobody at all, the victim themself - the
     * camera is already watching them - or an actor the timeline carries no track for.
     */
    private static boolean isVictimShot(@NotNull Optional<UUID> target, @NotNull UUID victimId, @NotNull ReplayTimeline timeline) {
        return target.isEmpty() || target.orElseThrow().equals(victimId) || timeline.getTrack(target.orElseThrow()).isEmpty();
    }

    /**
     * Who the victim's own strikes land on, prebuilt once per plan.
     * <p>
     * The resolver answers <em>who attacks next</em>, and when that is the victim the camera needs
     * the other half of the exchange: whoever their strike is about to hit. The reconstruction
     * scripts both halves of an attack from the same recorded instant - the striker's SWING and the
     * struck one's HURT - so the pairing is a lookup by time, with a small window to absorb the
     * factory's strict-ascending nudges. A strike with no flinch inside the window hit nobody, and
     * the caller falls back to holding on the victim, which is what a miss honestly looks like.
     */
    private record VictimStrikes(
            @NotNull List<Long> strikeTimesAscending,
            @NotNull List<Long> hurtTimesAscending,
            @NotNull List<UUID> hurtActors,
            long pairingWindowMs
    ) {

        static @NotNull VictimStrikes of(@NotNull ReplayTimeline timeline, @NotNull UUID victimId, long pairingWindowMs) {
            TreeSet<Long> strikes = new TreeSet<>();
            List<long[]> hurtsByTime = new ArrayList<>();
            List<UUID> hurtActorsByIndex = new ArrayList<>();
            for (ReplayActorTrack track : timeline.tracks()) {
                boolean isVictim = track.actorUniqueIdentifier().equals(victimId);
                noteStrikesAndHurts(track, isVictim, strikes, hurtsByTime, hurtActorsByIndex);
            }
            hurtsByTime.sort(Comparator.comparingLong(hurt -> hurt[0]));
            List<Long> hurtTimes = new ArrayList<>(hurtsByTime.size());
            List<UUID> hurtActors = new ArrayList<>(hurtsByTime.size());
            for (long[] hurt : hurtsByTime) {
                hurtTimes.add(hurt[0]);
                hurtActors.add(hurtActorsByIndex.get((int) hurt[1]));
            }
            return new VictimStrikes(List.copyOf(strikes), List.copyOf(hurtTimes), List.copyOf(hurtActors), pairingWindowMs);
        }

        private static void noteStrikesAndHurts(
                @NotNull ReplayActorTrack track,
                boolean isVictim,
                @NotNull TreeSet<Long> strikes,
                @NotNull List<long[]> hurtsByTime,
                @NotNull List<UUID> hurtActorsByIndex
        ) {
            for (ReplayKeyframe keyframe : track.keyframes()) {
                if (isVictim && (keyframe.effects().contains(ReplayKeyframeEffect.SWING)
                        || keyframe.effects().contains(ReplayKeyframeEffect.PROJECTILE_LAUNCH))) {
                    strikes.add(keyframe.timeMs());
                }
                if (!isVictim && keyframe.effects().contains(ReplayKeyframeEffect.HURT)) {
                    hurtsByTime.add(new long[]{keyframe.timeMs(), hurtActorsByIndex.size()});
                    hurtActorsByIndex.add(track.actorUniqueIdentifier());
                }
            }
        }

        /**
         * Whom the victim's first strike after this instant lands on, or empty when they never
         * strike again or the strike pairs with no flinch.
         */
        @NotNull Optional<UUID> struckAfter(long fromTimeExclusiveMs) {
            Long strikeTime = null;
            for (Long candidate : strikeTimesAscending) {
                if (candidate > fromTimeExclusiveMs) {
                    strikeTime = candidate;
                    break;
                }
            }
            if (strikeTime == null) {
                return Optional.empty();
            }

            UUID nearestActor = null;
            long nearestDistance = Long.MAX_VALUE;
            for (int index = 0; index < hurtTimesAscending.size(); index++) {
                long distance = Math.abs(hurtTimesAscending.get(index) - strikeTime);
                if (distance <= pairingWindowMs && distance < nearestDistance) {
                    nearestActor = hurtActors.get(index);
                    nearestDistance = distance;
                }
            }
            return Optional.ofNullable(nearestActor);
        }
    }

    /**
     * Every instant an attack fires, each once, ascending - where a target change can happen. Read
     * off the timeline directly rather than exposed by the resolver, which answers who and not
     * when-in-bulk.
     */
    private static @NotNull List<Long> attackTimesAscending(@NotNull ReplayTimeline timeline) {
        return timeline.tracks().stream()
                .flatMap(track -> track.keyframes().stream())
                .filter(keyframe -> keyframe.effects().contains(ReplayKeyframeEffect.SWING)
                        || keyframe.effects().contains(ReplayKeyframeEffect.PROJECTILE_LAUNCH))
                .map(ReplayKeyframe::timeMs)
                .collect(Collectors.toCollection(TreeSet::new))
                .stream().toList();
    }

    /**
     * The chained blend: the opening shot, overlaid by every handoff at or before this time, each
     * faded in over the transition window on a smoothstep. A handoff mid-window contributes its
     * fraction; one long past contributes wholly and the layers before it stop mattering.
     */
    private static @NotNull Shot chainAt(
            long timeMs,
            @NotNull DesiredShot opening,
            @NotNull List<Handoff> handoffs,
            long transitionMs
    ) {
        Shot shot = opening.at(timeMs);
        for (Handoff handoff : handoffs) {
            if (handoff.timeMs() > timeMs) {
                break;
            }
            double progress = Math.min(1.0D, (timeMs - handoff.timeMs()) / (double) transitionMs);
            shot = Shot.lerp(shot, handoff.shot().at(timeMs), smoothstep(progress));
        }
        return shot;
    }

    /**
     * The bearing a held shot opens with: wherever the chain has the camera at the instant of the
     * change, read as an angle from the victim. This is what makes running out of attackers turn
     * nothing - the new shot starts exactly where the old one stood.
     */
    private static double heldBearing(
            @NotNull ReplayActorTrack victimTrack,
            long timeMs,
            @NotNull DesiredShot opening,
            @NotNull List<Handoff> handoffs,
            long transitionMs
    ) {
        Shot current = chainAt(timeMs, opening, handoffs, transitionMs);
        return CameraShotComposer.bearingRadians(victimTrack.poseAt(timeMs), current.cameraPosition());
    }

    private static @NotNull DesiredShot attackerShot(
            @NotNull ReplayActorTrack victimTrack,
            @NotNull ReplayActorTrack attackerTrack,
            @NotNull CameraPathSettings config
    ) {
        return timeMs -> CameraShotComposer.behindVictim(
                victimTrack.poseAt(timeMs),
                attackerTrack.poseAt(timeMs),
                config.followDistanceBlocks(),
                config.cameraHeightOffsetBlocks(),
                config.focusHeightOffsetBlocks());
    }

    private static @NotNull DesiredShot victimShot(
            @NotNull ReplayActorTrack victimTrack,
            double bearingRadians,
            @NotNull CameraPathSettings config
    ) {
        return timeMs -> CameraShotComposer.atBearing(
                victimTrack.poseAt(timeMs),
                bearingRadians,
                config.followDistanceBlocks(),
                config.cameraHeightOffsetBlocks(),
                config.focusHeightOffsetBlocks());
    }

    /**
     * The closing shot: the held view of the death site. Under a pull-back ending the distance
     * grows linearly from the follow distance at the death moment to that plus the configured
     * drift at the final instant.
     */
    private static @NotNull DesiredShot deathShot(
            @NotNull ReplayActorTrack victimTrack,
            double bearingRadians,
            long deathMomentMs,
            long durationMs,
            @NotNull CameraPathSettings config
    ) {
        long tailMs = Math.max(1L, durationMs - deathMomentMs);
        boolean pullBack = config.postDeathBehaviorMode() == CameraPathSettings.PostDeathBehavior.PULL_BACK;
        return timeMs -> {
            double distance = config.followDistanceBlocks();
            if (pullBack) {
                double progress = Math.clamp((timeMs - deathMomentMs) / (double) tailMs, 0.0D, 1.0D);
                distance += config.postDeathPullBackBlocks() * progress;
            }
            return CameraShotComposer.atBearing(
                    victimTrack.poseAt(timeMs),
                    bearingRadians,
                    distance,
                    config.cameraHeightOffsetBlocks(),
                    config.focusHeightOffsetBlocks());
        };
    }

    /** Hermite smoothstep: eases both ends of a blend, so a glide neither starts nor lands hard. */
    private static double smoothstep(double progress) {
        return progress * progress * (3.0D - 2.0D * progress);
    }
}
