package com.minecraftcitiesnetwork.homelandsecurity.replay.timeline;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimelineFactory;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.PathfindingService;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayReconstructionSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.Firearms;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Scripts a murder replay from the recorded attacks - a best-effort reconstruction, and honest
 * about which parts are which.
 * <p>
 * An attack records where its <em>victim</em> stood, never the attacker. So every victim-side
 * keyframe is fact, every attacker-side one is inference: a shooter is placed by walking the
 * recorded shot angles back along the recorded distance, a melee attacker is stood a configured
 * offset short of the victim along the line they approached on. The same discipline as the case
 * screens applies to the cast - attacks are scoped through {@link CaseAttribution}, so a bystander
 * whose quarrel merely shared the fight never walks on stage.
 */
public class MurderReplayTimelineFactory implements ReplayTimelineFactory<MurderInvestigation> {

    /**
     * Below this, a horizontal direction has no meaning and a fallback answer is used instead.
     * Stays a constant on purpose: it is a divide-by-zero guard on a normalisation, not a
     * judgement about what a viewer can see, and there is no server setting that would sensibly
     * move it.
     */
    private static final double HORIZONTAL_EPSILON = 1.0E-6;

    /** Victims' hands are unrecorded; an invented weapon in one would read as a finding. */
    private static final byte @NotNull [] EMPTY_HAND = new byte[0];

    private final @NotNull Supplier<ReplaySettings> replayConfig;
    private final @NotNull Supplier<ReplayReconstructionSettings> reconstructionConfig;
    private final @NotNull PathfindingService pathfindingService;

    /**
     * @param replayConfig         suppliers, both of them, never values: {@code /hs reload} swaps
     *                             the config instances, and a captured one would script every
     *                             later replay by the settings this factory was built under
     * @param reconstructionConfig what the reconstruction may infer - what counts as a move, what
     *                             counts as a step, how much slack is worth standing through
     */
    public MurderReplayTimelineFactory(
            @NotNull Supplier<ReplaySettings> replayConfig,
            @NotNull Supplier<ReplayReconstructionSettings> reconstructionConfig,
            @NotNull PathfindingService pathfindingService
    ) {
        this.replayConfig = Objects.requireNonNull(replayConfig, "replayConfig");
        this.reconstructionConfig = Objects.requireNonNull(reconstructionConfig, "reconstructionConfig");
        this.pathfindingService = Objects.requireNonNull(pathfindingService, "pathfindingService");
    }

    @Override
    public @NotNull CompletableFuture<ReplayTimeline> createTimeline(@NotNull MurderInvestigation investigation) {
        Objects.requireNonNull(investigation, "investigation");
        // One read of each config per build: /hs reload swaps the supplied instances, and reading
        // them once here keeps a single timeline from being scripted under one rule set and walked
        // under another if a reload lands mid-build.
        ReplaySettings config = replayConfig.get();
        ReplayReconstructionSettings reconstruction = reconstructionConfig.get();
        // supplyAsync is enough: scripting reads only immutable DTOs, so it needs no tick and
        // holds no lock. The movement pass then composes with the pathfinder's own futures.
        return CompletableFuture
                .supplyAsync(() -> script(investigation, config, reconstruction))
                .thenCompose(draft -> insertWalks(draft, config, reconstruction));
    }

    /** Phase one: the authored keyframes, straight from the attacks, before any movement exists. */
    private @NotNull Draft script(
            @NotNull MurderInvestigation investigation,
            @NotNull ReplaySettings config,
            @NotNull ReplayReconstructionSettings reconstruction
    ) {
        UUID victimId = investigation.victim().uniqueIdentifier();
        FightDto fight = investigation.fight();

        // The database hands attacks back in no guaranteed order, and everything below - previous
        // keyframes, launch clamping, the timeline clock itself - leans on time. Sort first.
        List<AttackDto> attacks = new ArrayList<>(CaseAttribution.attacksInvolving(fight, victimId));
        attacks.sort(Comparator.comparingLong(attack -> attack.timestamp().toEpochMilliUtc()));

        // Fails the future; the replay manager turns it into a player-facing message.
        AttackDto killing = LethalAttacks.lastLethalOn(fight, victimId)
                .filter(_ -> !attacks.isEmpty())
                .orElseThrow(() -> new IllegalStateException("nothing to replay"));

        // The replay ends at the death it explains. The fight can outlive it - other people still
        // swinging - and anything after the killing blow belongs to a different story.
        long killingAtMs = killing.timestamp().toEpochMilliUtc();
        attacks.removeIf(attack -> attack.timestamp().toEpochMilliUtc() > killingAtMs);

        // The lead-in pushes every instant right, opening the replay on a standing scene instead
        // of mid-swing. It is also what makes a one-hit kill watchable at all: without it that
        // timeline is a single millisecond, and the first tick freezes it FINISHED before the
        // viewer has even joined.
        long leadInMs = config.leadInMs();
        long originMs = attacks.get(0).timestamp().toEpochMilliUtc();
        long durationMs = Math.max(1L, killingAtMs - originMs) + leadInMs;
        UUID worldId = attacks.get(0).location().world();

        Map<UUID, List<ReplayKeyframeImp>> keyframesByActor = new LinkedHashMap<>();
        for (AttackDto attack : attacks) {
            long timeMs = attack.timestamp().toEpochMilliUtc() - originMs + leadInMs;
            Optional<Point> attackerAt = Optional.empty();
            if (attack instanceof HazardAttackDto) {
                // Whoever put them in the hazard's way was not beside them when it hurt them: the
                // fisher stood at the foot of the cliff, not at the landing. Staged as a melee hit
                // they would be shown swinging there. Their part is the pull or the blow recorded
                // earlier, and that is staged from its own record.
                attackerAt = Optional.empty();
            } else if (attack instanceof ProjectileAttackDto projectile) {
                attackerAt = Optional.of(scriptShot(projectile, timeMs, config, keyframesByActor));
            } else if (attack instanceof AttackerAttackDto attackerAttack) {
                attackerAt = Optional.of(scriptMelee(attackerAttack, timeMs, config, keyframesByActor));
            }
            // An anonymous attack - a mob, a cactus - has no attacker to stage, only a victim, and
            // neither does a hazard.
            LocationDto struckAt = attack.location();
            float victimYaw = attackerAt
                    .map(at -> yawToward(struckAt.x(), struckAt.z(), at.x(), at.z()))
                    .orElse(0.0f);
            scriptVictim(attack, timeMs, victimYaw, killing, keyframesByActor);
        }

        // attacksInvolving already restricts the cast to this death, so this is the honesty check
        // made explicit rather than a filter that removes anyone today: no actor the case cannot
        // name as a participant may appear on stage.
        keyframesByActor.keySet().retainAll(CaseAttribution.caseParticipantIds(fight, victimId));
        insertEntrances(keyframesByActor, config, reconstruction);
        return new Draft(durationMs, worldId, keyframesByActor);
    }

    /**
     * Phase one and a half: everyone walks on. An actor's track begins at its first attack, and
     * without this it would simply exist there from the first frame, standing in a place the
     * recording never put it - or, spawned at the instant of the attack, appear out of nothing.
     * So each actor is placed a short way off and walks in, arriving exactly on its first
     * recorded moment. The replay hides it until this keyframe, so the walk-in is the entrance.
     * <p>
     * Nothing here reacts to anyone else: an attack moves its two participants and nobody else,
     * and an actor with no attack of its own never appears at all.
     */
    private static void insertEntrances(
            @NotNull Map<UUID, List<ReplayKeyframeImp>> keyframesByActor,
            @NotNull ReplaySettings config,
            @NotNull ReplayReconstructionSettings reconstruction
    ) {
        double entranceDistance = reconstruction.entranceDistanceBlocks();
        long walkInMs = Math.round(entranceDistance / config.walkPaceBlocksPerSecond() * 1000.0);

        for (Map.Entry<UUID, List<ReplayKeyframeImp>> entry : keyframesByActor.entrySet()) {
            List<ReplayKeyframeImp> track = entry.getValue();
            if (track.isEmpty()) {
                continue;
            }
            ReplayKeyframeImp arrival = track.get(0);
            long entranceMs = Math.max(0L, arrival.timeMs() - walkInMs);
            if (entranceMs >= arrival.timeMs()) {
                // The first attack is at the very start with no lead-in to walk through: there is
                // no room for an entrance, and inventing one would push the attack late.
                continue;
            }

            // Their own side of the square, deterministic per actor, so two actors entering the
            // same spot arrive from different directions instead of stacking.
            double angleRadians = Math.toRadians(Math.floorMod(entry.getKey().hashCode(), 360));
            List<ReplayKeyframeImp> withEntrance = new ArrayList<>(track.size() + 1);
            withEntrance.add(new ReplayKeyframeImp(
                    entranceMs,
                    arrival.x() + Math.cos(angleRadians) * entranceDistance,
                    arrival.y(),
                    arrival.z() + Math.sin(angleRadians) * entranceDistance,
                    arrival.yaw(), arrival.pitch(),
                    arrival.heldItemBytes(),
                    false,
                    EnumSet.noneOf(ReplayKeyframeEffect.class)));
            withEntrance.addAll(track);
            entry.setValue(withEntrance);
        }
    }

    /**
     * The shooter's side of a projectile hit. The origin is reconstructed by walking the recorded
     * shot angles back along the recorded distance from where the projectile arrived, and the
     * launch is scheduled early enough that a projectile at the configured speed lands exactly on
     * the hit.
     */
    private @NotNull Point scriptShot(
            @NotNull ProjectileAttackDto shot,
            long hitAtMs,
            @NotNull ReplaySettings config,
            @NotNull Map<UUID, List<ReplayKeyframeImp>> keyframesByActor
    ) {
        LocationDto target = shot.location();
        double yawRadians = Math.toRadians(shot.yawAngleAtShot());
        double pitchRadians = Math.toRadians(shot.pitchAngleAtShot());
        // Minecraft's look vector convention: yaw 0 faces +Z, positive pitch looks down.
        double directionX = -Math.sin(yawRadians) * Math.cos(pitchRadians);
        double directionY = -Math.sin(pitchRadians);
        double directionZ = Math.cos(yawRadians) * Math.cos(pitchRadians);
        double distance = shot.distanceFromTarget();
        Point origin = new Point(
                target.x() - directionX * distance,
                target.y() - directionY * distance,
                target.z() - directionZ * distance);

        // A gun's bullet arrives within ticks; timed at arrow speed the shooter would raise the
        // weapon a second before the hit and the tracer would lag it.
        boolean firearm = Firearms.isFirearm(shot.weaponBytes());
        double speed = firearm ? config.firearmProjectileSpeedBlocksPerSecond() : config.projectileSpeedBlocksPerSecond();
        double flightMs = distance / speed * 1000.0;
        // Clamped at zero: a shot loosed before the timeline opened still has to happen on it.
        // append() then keeps it after the shooter's previous keyframe.
        long launchAtMs = Math.max(0L, hitAtMs - Math.round(flightMs));

        ReplayProjectileShotImp flight = new ReplayProjectileShotImp(
                shot.projectileBytes(),
                target.x(),
                target.y(),
                target.z(),
                (int) Math.ceil(flightMs / 50.0),
                firearm);
        append(track(keyframesByActor, shot.attackerUniqueIdentifier()), new ReplayKeyframeImp(
                launchAtMs,
                origin.x(), origin.y(), origin.z(),
                (float) shot.yawAngleAtShot(),
                (float) shot.pitchAngleAtShot(),
                shot.weaponBytes(),
                false,
                EnumSet.of(ReplayKeyframeEffect.SWING, ReplayKeyframeEffect.PROJECTILE_LAUNCH),
                flight));
        return origin;
    }

    /**
     * The attacker's side of a melee hit. They stand the configured offset short of the victim,
     * on the line they approached along - which keeps someone swinging repeatedly at a standing
     * victim planted in one spot, instead of hopping to a fresh guess every hit. A first
     * appearance has no approach to read, so the angle is derived from the actor's identity:
     * deterministic, and different per actor, so two newcomers do not overlap on one square.
     */
    private @NotNull Point scriptMelee(
            @NotNull AttackerAttackDto attack,
            long timeMs,
            @NotNull ReplaySettings config,
            @NotNull Map<UUID, List<ReplayKeyframeImp>> keyframesByActor
    ) {
        UUID attackerId = attack.attackerUniqueIdentifier();
        LocationDto victimAt = attack.location();
        List<ReplayKeyframeImp> track = track(keyframesByActor, attackerId);

        ReplayKeyframeImp previous = track.isEmpty() ? null : track.get(track.size() - 1);
        double previousDx = previous == null ? 0.0 : victimAt.x() - previous.x();
        double previousDz = previous == null ? 0.0 : victimAt.z() - previous.z();
        double horizontal = Math.hypot(previousDx, previousDz);

        double approachX;
        double approachZ;
        if (previous != null && horizontal > HORIZONTAL_EPSILON) {
            approachX = previousDx / horizontal;
            approachZ = previousDz / horizontal;
        } else {
            double angleRadians = Math.toRadians(Math.floorMod(attackerId.hashCode(), 360));
            approachX = Math.cos(angleRadians);
            approachZ = Math.sin(angleRadians);
        }

        double offset = config.meleeAttackerOffsetBlocks();
        Point attackerAt = new Point(
                victimAt.x() - approachX * offset,
                victimAt.y(),
                victimAt.z() - approachZ * offset);

        byte[] heldItem = attack instanceof WeaponAttackDto weaponAttack ? weaponAttack.weaponBytes() : EMPTY_HAND;
        append(track, new ReplayKeyframeImp(
                timeMs,
                attackerAt.x(), attackerAt.y(), attackerAt.z(),
                yawToward(attackerAt.x(), attackerAt.z(), victimAt.x(), victimAt.z()),
                0.0f,
                heldItem,
                false,
                EnumSet.of(ReplayKeyframeEffect.SWING)));
        return attackerAt;
    }

    /**
     * The receiving side of any hit - the one position an attack actually records. The victim
     * faces the reconstructed attacker when there is one, and holds nothing.
     */
    private void scriptVictim(
            @NotNull AttackDto attack,
            long timeMs,
            float yaw,
            @NotNull AttackDto killing,
            @NotNull Map<UUID, List<ReplayKeyframeImp>> keyframesByActor
    ) {
        LocationDto victimAt = attack.location();
        EnumSet<ReplayKeyframeEffect> effects = EnumSet.noneOf(ReplayKeyframeEffect.class);
        if (attack.wasHit()) {
            // A miss still places both parties - the arrow's owner was there - but nobody flinches
            // at an arrow that landed in the dirt.
            effects.add(ReplayKeyframeEffect.HURT);
        }
        if (attack.uniqueIdentifier().equals(killing.uniqueIdentifier())) {
            effects.add(ReplayKeyframeEffect.DEATH);
        }

        append(track(keyframesByActor, attack.victimUniqueIdentifier()), new ReplayKeyframeImp(
                timeMs,
                victimAt.x(), victimAt.y(), victimAt.z(),
                yaw,
                0.0f,
                EMPTY_HAND,
                false,
                effects));
    }

    /** Phase two: decide how each actor covers the ground between their authored keyframes. */
    private @NotNull CompletableFuture<ReplayTimeline> insertWalks(
            @NotNull Draft draft,
            @NotNull ReplaySettings config,
            @NotNull ReplayReconstructionSettings reconstruction
    ) {
        List<UUID> actorIds = new ArrayList<>();
        List<CompletableFuture<List<ReplayKeyframe>>> trackFutures = new ArrayList<>();
        for (Map.Entry<UUID, List<ReplayKeyframeImp>> actor : draft.keyframesByActor().entrySet()) {
            actorIds.add(actor.getKey());
            trackFutures.add(planTrack(actor.getValue(), config, reconstruction));
        }
        return CompletableFuture.allOf(trackFutures.toArray(new CompletableFuture<?>[0]))
                .thenApply(_ -> {
                    List<ReplayActorTrack> tracks = new ArrayList<>(actorIds.size());
                    for (int index = 0; index < actorIds.size(); index++) {
                        tracks.add(new ReplayActorTrackImp(actorIds.get(index), trackFutures.get(index).join()));
                    }
                    return new ReplayTimelineImp(draft.durationMs(), draft.worldUniqueIdentifier(), tracks);
                });
    }

    /**
     * One actor's movement plan. A cross-map gap - implied speed beyond the teleport fallback -
     * snaps, decided first and synchronously because no walk could honestly cover it. Every other
     * gap is walked the way a player walks: stand at the last recorded moment, depart late, and
     * cover the ground at walk pace so the arrival lands exactly on the recorded instant. Which
     * way the actor goes is the actor's business at render time; {@link #walkKeyframes} decides
     * only when it sets off.
     */
    private @NotNull CompletableFuture<List<ReplayKeyframe>> planTrack(
            @NotNull List<ReplayKeyframeImp> authored,
            @NotNull ReplaySettings config,
            @NotNull ReplayReconstructionSettings reconstruction
    ) {
        double teleportFallbackSpeed = config.teleportFallbackSpeedBlocksPerSecond();
        List<ReplayKeyframeImp> resolved = new ArrayList<>(authored);
        for (int index = 1; index < resolved.size(); index++) {
            ReplayKeyframeImp from = resolved.get(index - 1);
            ReplayKeyframeImp to = resolved.get(index);
            // Tracks are strictly ascending, so the gap is at least a millisecond - never zero.
            double gapSeconds = (to.timeMs() - from.timeMs()) / 1000.0;
            if (distance(from, to) / gapSeconds > teleportFallbackSpeed) {
                resolved.set(index, to.asTeleportArrival());
            }
        }

        List<CompletableFuture<List<ReplayKeyframe>>> walkFutures = new ArrayList<>();
        for (int index = 1; index < resolved.size(); index++) {
            walkFutures.add(planWalk(resolved.get(index - 1), resolved.get(index), config, reconstruction));
        }
        return CompletableFuture.allOf(walkFutures.toArray(new CompletableFuture<?>[0]))
                .thenApply(_ -> {
                    List<ReplayKeyframe> out = new ArrayList<>();
                    out.add(resolved.get(0));
                    for (int index = 1; index < resolved.size(); index++) {
                        out.addAll(walkFutures.get(index - 1).join());
                        out.add(resolved.get(index));
                    }
                    return out;
                });
    }

    private @NotNull CompletableFuture<List<ReplayKeyframe>> planWalk(
            @NotNull ReplayKeyframeImp from,
            @NotNull ReplayKeyframeImp to,
            @NotNull ReplaySettings config,
            @NotNull ReplayReconstructionSettings reconstruction
    ) {
        if (to.isTeleportArrival()) {
            // A snap needs no route and no departure: the arrival keyframe already holds the
            // actor at 'from' until the instant it lands.
            return CompletableFuture.completedFuture(List.of());
        }
        if (distance(from, to) < reconstruction.microJitterBlocks()) {
            // Not a move, just recorded jitter: staging a departure for it would sprinkle
            // meaningless one-millisecond holds through every stationary track. The pause cutter
            // reads the same gap as dead through its own epsilon.
            return CompletableFuture.completedFuture(List.of());
        }
        // Everything else is timing only: WHEN the actor stands and when it departs. Where it
        // walks is not decided here any more - routes are resolved at render time, against a world
        // whose chunks the watching viewers keep loaded. Searching from here ran against chunks
        // nobody had loaded yet, so the searches failed, the failures degraded silently to
        // straight lines, and the actors cut through every wall between the two points. One source
        // of routes now, and it is the one that can actually see the world. That is also why a
        // gap under the tiny-hop threshold no longer branches: the distinction it drew was 'worth
        // a path search or not', and nothing here searches.
        return CompletableFuture.completedFuture(walkKeyframes(from, to, config, reconstruction));
    }

    /**
     * The idle-then-walk keyframes for one gap. A player stands somewhere and then walks; nobody
     * covers ten blocks over thirty seconds as one continuous drift, which is exactly what the
     * plain lerp between two distant keyframes shows. So the slack in a gap becomes standing
     * time - a hold keyframe pins the actor at the departure position - and the movement itself
     * runs at walk pace into the recorded arrival. A gap with no slack skips the hold and becomes
     * a continuous run over the whole interval. Never a drift, and never a snap invented here.
     */
    private static @NotNull List<ReplayKeyframe> walkKeyframes(
            @NotNull ReplayKeyframeImp from,
            @NotNull ReplayKeyframeImp to,
            @NotNull ReplaySettings config,
            @NotNull ReplayReconstructionSettings reconstruction
    ) {
        // Tracks are strictly ascending, so the gap is at least a millisecond - never zero.
        long gapMs = to.timeMs() - from.timeMs();

        // Walk pace when there is time to spare; when there is not, the clamp turns the walk into
        // a continuous run that still arrives exactly on the recorded instant. Floored at one
        // millisecond so an extreme configured pace cannot put the departure on the arrival.
        long travelMs = Math.min(gapMs,
                Math.max(1L, Math.round(distance(from, to) / config.walkPaceBlocksPerSecond() * 1000.0)));
        long departMs = to.timeMs() - travelMs;

        if (departMs - from.timeMs() <= reconstruction.minHoldSlackMillis()) {
            // No slack worth standing through: the actor simply departs at once.
            return List.of();
        }
        // The idle: the actor stands where the last moment left them - same look, same held item,
        // so the switch to the next item is drawn on the walk, not while standing.
        return List.of(new ReplayKeyframeImp(
                departMs,
                from.x(), from.y(), from.z(),
                from.yaw(), from.pitch(),
                from.heldItemBytes(),
                false,
                EnumSet.noneOf(ReplayKeyframeEffect.class)));
    }

    private static @NotNull List<ReplayKeyframeImp> track(
            @NotNull Map<UUID, List<ReplayKeyframeImp>> keyframesByActor,
            @NotNull UUID actorId
    ) {
        return keyframesByActor.computeIfAbsent(actorId, _ -> new ArrayList<>());
    }

    /**
     * Appends to a track, keeping it strictly ascending. Attacks arrive in time order, but two can
     * share a millisecond, and a clamped projectile launch can land exactly on the shooter's
     * previous keyframe. The later one is nudged forward rather than dropped - both happened.
     */
    private static void append(@NotNull List<ReplayKeyframeImp> track, @NotNull ReplayKeyframeImp keyframe) {
        if (!track.isEmpty()) {
            long floorMs = track.get(track.size() - 1).timeMs() + 1;
            if (keyframe.timeMs() < floorMs) {
                keyframe = keyframe.atTimeMs(floorMs);
            }
        }
        track.add(keyframe);
    }

    /** Minecraft yaw from one point towards another: 0 faces +Z, 90 faces -X. */
    private static float yawToward(double fromX, double fromZ, double toX, double toZ) {
        return (float) Math.toDegrees(Math.atan2(fromX - toX, toZ - fromZ));
    }

    private static double distance(@NotNull ReplayKeyframe from, @NotNull ReplayKeyframe to) {
        return distance(from.x(), from.y(), from.z(), to.x(), to.y(), to.z());
    }

    private static double distance(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** The scripted-but-unwalked timeline: authored keyframes per actor, before the movement pass. */
    private record Draft(long durationMs, @NotNull UUID worldUniqueIdentifier, @NotNull Map<UUID, List<ReplayKeyframeImp>> keyframesByActor) {
    }

    /** A reconstructed position - somewhere no attack row ever stored, only implied. */
    private record Point(double x, double y, double z) {
    }
}
