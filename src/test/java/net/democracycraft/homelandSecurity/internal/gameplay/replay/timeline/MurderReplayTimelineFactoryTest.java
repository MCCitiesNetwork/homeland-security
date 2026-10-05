package net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayProjectileShot;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.api.util.pathfinding.PathfindingService;
import net.democracycraft.homelandSecurity.fixtures.Fights;
import net.democracycraft.homelandSecurity.fixtures.Players;
import net.democracycraft.homelandSecurity.internal.data.config.game.ReplayConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayReconstructionConfig;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

/**
 * The reconstruction rules of a murder replay: what the recorded attacks honestly imply, and
 * nothing more. Positions here decide where actors stand in front of a detective, so the same
 * discipline as attribution applies - a bystander's quarrel never reaches the stage, and the
 * script ends at the death it explains.
 * <p>
 * The movement rules, which these tests are the specification of:
 * <ul>
 *   <li>An attack produces keyframes on exactly its two participants and on nobody else. An actor
 *       is built only out of the attacks it appears in, so nothing propagates - which is the same
 *       rule the case screens follow, applied to a stage instead of a suspect list.</li>
 *   <li>Every actor walks its own path on its own clock. Two actors' movements overlap in time
 *       freely; nothing is serialised, because the recording never put them in an order.</li>
 *   <li>An actor walks on before its first recorded moment rather than appearing out of nothing,
 *       and the walk-on is dropped rather than allowed to move that moment.</li>
 * </ul>
 */
class MurderReplayTimelineFactoryTest {

    /** Round numbers where possible; the walk pace is the production default, 4.3 b/s. */
    private static final ReplayConfig CONFIG = new ReplayConfig(
            2,        // tick period
            1.0,      // default speed multiplier
            0.25,     // min speed multiplier
            8.0,      // max speed multiplier
            1.5,      // melee attacker offset
            4.3,      // walk pace: the speed an actor with slack covers ground at, not a band
            20.0,     // teleport fallback speed: beyond this a gap snaps instead of running
            0.0,      // lead-in, seconds: zero keeps every timing expectation below undisplaced
            0.75,     // pause trim margin, seconds
            true,     // play fight pauses: the factory never reads it, distinct from default anyway
            "<red>Victim", "<gold>Suspect", "<white>%name%", "<yellow>Next to attack", "<gray>Done",
            1.0,      // marker scale
            0.4,      // marker vertical offset
            50.0,     // projectile speed, blocks per second
            200.0, "end_rod", 0.5, "smoke", // firearm speed, tracer particle, spacing, muzzle flash
            "current",
            5.0);     // viewer teleport offset

    /**
     * The reconstruction thresholds, at exactly the values they had while they were constants in
     * the factory - so every expectation below still means what it meant when they were spelled
     * into the code - plus the entrance distance at its shipped default.
     */
    private static final ReplayReconstructionConfig RECONSTRUCTION = new ReplayReconstructionConfig(
            0.05,     // micro-jitter blocks: under this a difference is not a move at all
            4.0,      // entrance distance blocks: how far off an actor starts its walk-on
            50L,      // min hold slack millis: shorter slack is not worth standing through
            0.05,     // activity position epsilon blocks, for the pause cutter
            300L,     // authored facing window millis
            900L);    // weapon draw window millis

    /**
     * How long the walk-on takes under {@link #CONFIG} and {@link #RECONSTRUCTION}: 4 blocks at
     * 4.3 blocks per second. Spelled as the rule's own arithmetic rather than as 930, so a change
     * to either number shows up as a changed expectation instead of a mystery.
     */
    private static final long WALK_IN_MS = Math.round(4.0 / 4.3 * 1_000.0);

    @Test
    @DisplayName("attacks fed out of timestamp order come out strictly ascending per track")
    void sortsAttacksBeforeScripting() {
        // Recorded in reverse: the database guarantees no order, and every rule leans on time.
        long base = 1_672_531_200_000L; // 2023-01-01T00:00:00Z, far from both zero and now
        Fights brawl = fight().at(12.5, 71.0, -8.25);
        brawl.killAt(base + 8_000, ALICE, BOB)
                .meleeAt(base + 4_000, ALICE, BOB)
                .meleeAt(base + 6_000, ALICE, BOB);

        ReplayTimeline timeline = timelineOf(brawl.build(), BOB);

        assertThat(timeline.getDurationMs()).isEqualTo(4_000L);
        assertThat(timeline.getWorldUniqueIdentifier()).isEqualTo(Players.OVERWORLD);
        for (ReplayActorTrack track : timeline.getTracks()) {
            assertStrictlyAscending(track);
        }
        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        assertThat(bob.getKeyframes())
                .extracting(ReplayKeyframe::getTimeMs)
                .containsExactly(0L, 2_000L, 4_000L);
        assertThat(bob.getKeyframes().get(2).getEffects())
                .as("the killing blow anchors the death at the end of the sorted script")
                .contains(ReplayKeyframeEffect.DEATH);
    }

    @Test
    @DisplayName("the replay ends at the killing blow; later hits are somebody else's story")
    void dropsAttacksAfterTheKillingBlow() {
        FightDto brawl = fight().at(3.5, 64.0, 9.5)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .melee(CARL, BOB)  // a swing at the body, after the death this replay explains
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        assertThat(timeline.getDurationMs()).isEqualTo(1_000L);
        assertThat(actorsOf(timeline)).containsExactlyInAnyOrder(ALICE, BOB);
        assertThat(timeline.getTrack(CARL)).isNull();
    }

    @Test
    @DisplayName("the lead-in opens the replay on a standing scene, and rescues a one-hit kill")
    void theLeadInDisplacesTheWholeScript() {
        // Without a lead-in a single-blow fight is a one-millisecond timeline: the first tick
        // freezes it FINISHED before the viewer has joined, and resume and speed then do nothing.
        ReplayConfig withLeadIn = new ReplayConfig(
                2, 1.0, 0.25, 8.0, 1.5,
                4.3,      // walk pace
                20.0,
                3.0,      // lead-in, seconds - the value under test
                0.75, true, "<red>Victim", "<gold>Suspect", "<white>%name%", "<yellow>Next to attack", "<gray>Done",
                1.0, 0.4, 50.0, 200.0, "end_rod", 0.5, "smoke", "current", 5.0);
        MurderReplayTimelineFactory factory =
                new MurderReplayTimelineFactory(() -> withLeadIn, () -> RECONSTRUCTION, new CannedPaths());

        FightDto oneHitKill = fight().at(21.5, 68.0, -3.75).kill(ALICE, BOB).build();
        ReplayTimeline timeline = factory.createTimeline(investigationOf(oneHitKill, BOB)).join();

        assertThat(timeline.getDurationMs())
                .as("three quiet seconds, then the blow - a watchable script, not a single frame")
                .isEqualTo(3_001L);
        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        assertThat(bob.getKeyframes())
                .extracting(ReplayKeyframe::getTimeMs)
                .as("the quiet seconds are also what buys room for the walk-on ahead of the blow")
                .containsExactly(3_000L - WALK_IN_MS, 3_000L);
        assertThat(bob.poseAt(0).getX())
                .as("before the walk-on begins the clamp holds everyone where they entered from")
                .isEqualTo(bob.getKeyframes().getFirst().getX());
    }

    @Test
    void failsTheFutureWhenThereIsNoKillingBlow() {
        FightDto brawl = fight().melee(ALICE, BOB).build();

        CompletableFuture<ReplayTimeline> future =
                factory(new CannedPaths()).createTimeline(investigationOf(brawl, BOB));

        assertThatThrownBy(future::join)
                .isInstanceOf(CompletionException.class)
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .hasRootCauseMessage("nothing to replay");
    }

    @Test
    @DisplayName("a bystander exchange in the same fight puts nobody on stage")
    void bystanderExchangeContributesNoTrack() {
        FightDto brawl = fight()
                .melee(CARL, DANA)
                .melee(DANA, CARL)
                .kill(ALICE, BOB)
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        assertThat(actorsOf(timeline)).containsExactlyInAnyOrder(ALICE, BOB);
        assertThat(timeline.getTrack(CARL)).isNull();
        assertThat(timeline.getTrack(DANA)).isNull();
        assertThat(timeline.getDurationMs())
                .as("one instantaneous killing still makes a playable timeline")
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("a melee attacker stands the configured offset short of the victim, facing them")
    void placesAMeleeAttackerOnTheirApproachLine() {
        // BOB strikes ALICE at P1, so ALICE has a recorded position to approach from; her next
        // swing lands where BOB stands at P2, and she is placed 1.5 blocks short of it on the
        // P1->P2 line: unit vector (0.8, 0, 0.6) off a 3-4-5 triangle.
        FightDto brawl = fight()
                .at(10.0, 64.0, 20.0).melee(BOB, ALICE)
                .at(14.0, 64.0, 23.0).melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        ReplayActorTrack alice = timeline.getTrack(ALICE);
        assertThat(alice).isNotNull();
        // Selected by effect, not by index: the idle-then-walk pass may weave a hold keyframe in
        // ahead of the swing, and the placement rule under test cares only about the swing itself.
        ReplayKeyframe swing = alice.getKeyframes().stream()
                .filter(keyframe -> keyframe.getEffects().contains(ReplayKeyframeEffect.SWING))
                .findFirst()
                .orElseThrow();
        assertThat(swing.getX()).isCloseTo(14.0 - 0.8 * 1.5, within(1.0E-9));
        assertThat(swing.getY()).isCloseTo(64.0, within(1.0E-9));
        assertThat(swing.getZ()).isCloseTo(23.0 - 0.6 * 1.5, within(1.0E-9));
        float expectedYaw = (float) Math.toDegrees(Math.atan2(12.8 - 14.0, 23.0 - 22.1));
        assertThat(swing.getYaw()).isCloseTo(expectedYaw, within(0.01f));
        assertThat(swing.getEffects()).containsExactly(ReplayKeyframeEffect.SWING);
        assertThat(swing.getHeldItemBytes()).isEqualTo(Fights.swordBytes());

        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        float expectedVictimYaw = (float) Math.toDegrees(Math.atan2(14.0 - 12.8, 22.1 - 23.0));
        // First HURT keyframe, not an index: BOB's own hop to the swing gains a hold keyframe.
        ReplayKeyframe struck = bob.getKeyframes().stream()
                .filter(keyframe -> keyframe.getEffects().contains(ReplayKeyframeEffect.HURT))
                .findFirst()
                .orElseThrow();
        assertThat(struck.getYaw())
                .as("the victim turns towards the reconstructed attacker")
                .isCloseTo(expectedVictimYaw, within(0.01f));
    }

    @Test
    @DisplayName("two first-time attackers land on different squares")
    void firstAppearanceAnglesDoNotOverlap() {
        FightDto brawl = fight().at(50.5, 68.0, -12.5)
                .melee(CARL, BOB)
                .melee(DANA, BOB)
                .kill(ALICE, BOB)
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        // Selected by effect, not by index: DANA's first swing is a second into the script, so her
        // track opens on the entrance keyframe that walks her on. The placement rule under test is
        // about where the swing lands.
        ReplayKeyframe carl = firstSwing(timeline, CARL);
        ReplayKeyframe dana = firstSwing(timeline, DANA);
        assertThat(Math.hypot(carl.getX() - 50.5, carl.getZ() + 12.5)).isCloseTo(1.5, within(1.0E-9));
        assertThat(Math.hypot(dana.getX() - 50.5, dana.getZ() + 12.5)).isCloseTo(1.5, within(1.0E-9));
        assertThat(carl.getY()).isEqualTo(68.0);
        assertThat(Math.hypot(carl.getX() - dana.getX(), carl.getZ() - dana.getZ()))
                .as("the fallback angle is per-actor, so newcomers spread around the victim")
                .isGreaterThan(0.1);
    }

    @Test
    @DisplayName("a projectile shooter is reconstructed back along the recorded shot line")
    void reconstructsAProjectileOrigin() {
        // The melee opens the clock so the launch has room to happen before the hit.
        FightDto brawl = fight()
                .at(0.0, 64.0, 0.0).melee(ALICE, BOB)
                .at(100.5, 65.25, -40.75).shotKillFrom(ALICE, BOB, 8.0, 45.0, -30.0)
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        // origin = P - dir(yaw, pitch) * distance, with Minecraft's look vector convention.
        double yawRadians = Math.toRadians(45.0);
        double pitchRadians = Math.toRadians(-30.0);
        double expectedX = 100.5 + Math.sin(yawRadians) * Math.cos(pitchRadians) * 8.0;
        double expectedY = 65.25 + Math.sin(pitchRadians) * 8.0;
        double expectedZ = -40.75 - Math.cos(yawRadians) * Math.cos(pitchRadians) * 8.0;

        ReplayActorTrack alice = timeline.getTrack(ALICE);
        assertThat(alice).isNotNull();
        ReplayKeyframe launch = alice.getKeyframes().get(1);
        assertThat(launch.getX()).isCloseTo(expectedX, within(1.0E-6));
        assertThat(launch.getY()).isCloseTo(expectedY, within(1.0E-6));
        assertThat(launch.getZ()).isCloseTo(expectedZ, within(1.0E-6));
        assertThat(launch.getYaw()).isEqualTo(45.0f);
        assertThat(launch.getPitch()).isEqualTo(-30.0f);
        assertThat(launch.getTimeMs())
                .as("8 blocks at 50 blocks per second is 160ms of flight before the 1000ms hit")
                .isEqualTo(840L);
        assertThat(launch.getEffects())
                .containsExactlyInAnyOrder(ReplayKeyframeEffect.SWING, ReplayKeyframeEffect.PROJECTILE_LAUNCH);
        assertThat(launch.getHeldItemBytes()).isEqualTo(Fights.bowBytes());

        ReplayProjectileShot shot = launch.getProjectileShot();
        assertThat(shot).isNotNull();
        assertThat(shot.getTargetX()).isEqualTo(100.5);
        assertThat(shot.getTargetY()).isEqualTo(65.25);
        assertThat(shot.getTargetZ()).isEqualTo(-40.75);
        assertThat(shot.getFlightTicks()).isEqualTo(4);
        assertThat(shot.getProjectileBytes()).isEqualTo(Fights.arrowBytes());
    }

    @Test
    @DisplayName("movement beyond the teleport fallback speed becomes a teleport, and asks for no path")
    void impliedSpeedOverTheTeleportFallbackBecomesATeleportArrival() {
        // 100 blocks in one second: past even the 20 b/s running band, so only a snap is honest.
        FightDto brawl = fight()
                .at(0.0, 64.0, 0.0).melee(ALICE, BOB)
                .at(100.0, 64.0, 0.0).kill(ALICE, BOB)
                .build();
        CannedPaths paths = new CannedPaths();
        paths.canned = List.of(new Location(mock(World.class), 50.0, 64.0, 0.0));
        MurderReplayTimelineFactory factory = new WorldPinnedFactory(() -> CONFIG, paths, mock(World.class));

        ReplayTimeline timeline = factory.createTimeline(investigationOf(brawl, BOB)).join();

        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        assertThat(bob.getKeyframes()).hasSize(2);
        assertThat(bob.getKeyframes().get(0).isTeleportArrival()).isFalse();
        assertThat(bob.getKeyframes().get(1).isTeleportArrival()).isTrue();
        assertThat(bob.getKeyframes().get(1).getEffects())
                .as("the rebuild that flags the snap keeps the death it carries")
                .contains(ReplayKeyframeEffect.DEATH);
        assertThat(paths.requests)
                .as("every gap in this fight snaps, so the pathfinder is never consulted")
                .isZero();
    }

    @Test
    @DisplayName("a gap with no slack runs continuously along the route: no hold, no snap")
    void aGapWithNoSlackRunsContinuouslyAlongTheRoute() {
        // 10 blocks in one second: no time to stand at the 4.3 b/s walk pace, nowhere near the
        // 20 b/s snap band. The clamp turns the walk into a run over the whole interval - depart
        // at once, no hold keyframe - and the pathfinder is still consulted, because even a fast
        // run should bend around walls rather than sprint through them.
        FightDto brawl = fight()
                .at(0.0, 64.0, 0.0).melee(ALICE, BOB)
                .at(10.0, 64.0, 0.0).kill(ALICE, BOB)
                .build();
        World world = mock(World.class);
        CannedPaths paths = new CannedPaths();
        paths.canned = List.of(new Location(world, 5.0, 64.0, 0.0));
        MurderReplayTimelineFactory factory = new WorldPinnedFactory(() -> CONFIG, paths, world);

        ReplayTimeline timeline = factory.createTimeline(investigationOf(brawl, BOB)).join();

        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        assertThat(bob.getKeyframes())
                .extracting(ReplayKeyframe::getTimeMs)
                .as("no slack to stand in, so the two recorded moments are the whole track")
                .containsExactly(0L, 1_000L);
        assertThat(bob.getKeyframes())
                .as("a running actor reads cleaner than a snap, so no keyframe is marked one")
                .noneMatch(ReplayKeyframe::isTeleportArrival);
        assertThat(bob.getKeyframes().get(1).getEffects()).contains(ReplayKeyframeEffect.DEATH);
        assertThat(paths.requests)
                .as("""
                        The timeline no longer routes at all - it decides WHEN, and the actor \
                        resolves HOW at render time against a world whose chunks the viewers keep \
                        loaded. Searching from here ran over chunks nobody had loaded, every \
                        search failed, and the silent straight-line degrade walked actors through \
                        walls.""")
                .isZero();
    }

    @Test
    @DisplayName("a gap with slack takes the route late: stand, then waypoints paced at walk speed")
    void stagesTheDepartureWithoutRoutingAtBuildTime() {
        // Five blocks with three seconds to cover them: at 4.3 b/s the walk needs only ~1.16s, so
        // the actor stands and departs late. The geometry of that walk is NOT decided here - the
        // hold and the arrival are the whole track, and the actor routes between them at render
        // time, where the world is loaded and a wall can actually be seen.
        Fights brawl = fight();
        brawl.at(0.0, 64.0, 0.0).melee(ALICE, BOB)
                .pause(2)
                .at(3.0, 64.0, 4.0).kill(ALICE, BOB);
        World world = mock(World.class);
        CannedPaths paths = new CannedPaths();
        paths.canned = List.of(new Location(world, 1.0, 64.0, 2.0));
        MurderReplayTimelineFactory factory = new WorldPinnedFactory(() -> CONFIG, paths, world);

        ReplayTimeline timeline = factory.createTimeline(investigationOf(brawl.build(), BOB)).join();

        long travelMs = Math.round(5.0 / 4.3 * 1_000.0);     // (0,64,0) -> (3,64,4) is 5 blocks
        long departureMs = 3_000L - travelMs;

        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        assertThat(bob.getKeyframes()).hasSize(3);

        ReplayKeyframe hold = bob.getKeyframes().get(1);
        assertThat(hold.getTimeMs())
                .as("departure leaves exactly enough time to walk the distance at 4.3 b/s")
                .isEqualTo(departureMs);
        assertThat(hold.getX()).isEqualTo(0.0);
        assertThat(hold.getY()).isEqualTo(64.0);
        assertThat(hold.getZ()).isEqualTo(0.0);
        assertThat(hold.getEffects()).isEmpty();
        assertThat(hold.isTeleportArrival()).isFalse();

        assertThat(bob.getKeyframes().get(2).getTimeMs()).isEqualTo(3_000L);
        assertThat(bob.getKeyframes().get(2).getEffects()).contains(ReplayKeyframeEffect.DEATH);
        assertThat(paths.requests).as("routing belongs to render time now").isZero();
        assertStrictlyAscending(bob);
    }

    @Test
    @DisplayName("a distant slow gap idles then walks: stand still, depart late, arrive on the instant")
    void aDistantSlowGapIdlesThenWalks() {
        // 10 blocks with thirty seconds to cover them. The old model lerped the whole gap: a
        // 0.33 b/s drift no player ever performs. Now the actor stands at the first moment,
        // departs ~2.3s before the end and walks the line at 4.3 b/s into the recorded kill.
        Fights brawl = fight();
        brawl.at(0.0, 64.0, 0.0).melee(ALICE, BOB)
                .pause(29)
                .at(10.0, 64.0, 0.0).kill(ALICE, BOB);
        World world = mock(World.class);
        // An empty canned route: the search finds nothing, so the straight line stands in.
        MurderReplayTimelineFactory factory = new WorldPinnedFactory(() -> CONFIG, new CannedPaths(), world);

        ReplayTimeline timeline = factory.createTimeline(investigationOf(brawl.build(), BOB)).join();

        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        assertThat(bob.getKeyframes()).hasSize(3);
        ReplayKeyframe start = bob.getKeyframes().get(0);
        ReplayKeyframe hold = bob.getKeyframes().get(1);
        assertThat(hold.getTimeMs())
                .as("departure leaves just enough time to cover 10 blocks at 4.3 b/s")
                .isCloseTo(30_000L - Math.round(10.0 / 4.3 * 1_000.0), within(50L));
        assertThat(hold.getX()).isEqualTo(start.getX());
        assertThat(hold.getY()).isEqualTo(start.getY());
        assertThat(hold.getZ()).isEqualTo(start.getZ());
        assertThat(hold.getYaw()).isEqualTo(start.getYaw());
        assertThat(hold.getHeldItemBytes())
                .as("the idle keeps the old item; any switch is drawn on the walk")
                .isEqualTo(start.getHeldItemBytes());
        assertThat(hold.getEffects()).isEmpty();
        assertThat(hold.isTeleportArrival()).isFalse();

        assertThat(bob.poseAt(hold.getTimeMs() - 1_000L).getX())
                .as("just before departure the actor still stands at the first moment")
                .isEqualTo(0.0);
        long midwalkMs = hold.getTimeMs() + (30_000L - hold.getTimeMs()) / 2;
        assertThat(bob.poseAt(midwalkMs).getX())
                .as("midway through the walk the actor is genuinely underway")
                .isStrictlyBetween(0.0, 10.0);
        assertThat(bob.getKeyframes().get(2).getTimeMs())
                .as("the arrival lands exactly on the recorded instant")
                .isEqualTo(30_000L);
        assertThat(bob.getKeyframes().get(2).getEffects()).contains(ReplayKeyframeEffect.DEATH);
        assertStrictlyAscending(bob);
    }

    @Test
    @DisplayName("a tiny hop asks for no path but still departs late - no invisible drift")
    void aTinyHopSkipsPathfindingButStillHolds() {
        // One block in ten seconds. A route search under a player's step is never worth its cost,
        // but the staged departure very much is: lerped straight across, the actor would drift at
        // 0.1 blocks per second - invisible motion that also marks the whole gap as movement for
        // the pause cutter. Held, the actor stands still and covers the block in one late step.
        Fights brawl = fight();
        brawl.at(0.0, 64.0, 0.0).melee(ALICE, BOB)
                .pause(9)
                .at(1.0, 64.0, 0.0).kill(ALICE, BOB);
        World world = mock(World.class);
        CannedPaths paths = new CannedPaths();
        paths.canned = List.of(new Location(world, 0.5, 64.0, 0.0));
        MurderReplayTimelineFactory factory = new WorldPinnedFactory(() -> CONFIG, paths, world);

        ReplayTimeline timeline = factory.createTimeline(investigationOf(brawl.build(), BOB)).join();

        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        // One block at 4.3 b/s is a 233ms step, so the hold sits at 10000 - 233.
        assertThat(bob.getKeyframes())
                .extracting(ReplayKeyframe::getTimeMs)
                .containsExactly(0L, 9_767L, 10_000L);
        assertThat(bob.getKeyframes().get(1).getX())
                .as("the hold keeps the departure position; only the last step moves")
                .isEqualTo(0.0D);
        assertThat(paths.requests)
                .as("a search under the tiny-hop threshold is never worth its cost")
                .isZero();
    }

    @Test
    @DisplayName("what counts as a move is configured: above the jitter threshold, a step is staged")
    void theMicroJitterThresholdIsRead() {
        // Half a block covered over ten seconds. Under the shipped 0.05 threshold that is a real
        // (if small) move, so the actor stands and steps late; raise the threshold above it and
        // the same gap is jitter - nothing staged, and the pause cutter reads the gap as dead.
        Fights brawl = fight();
        brawl.at(0.0, 64.0, 0.0).melee(ALICE, BOB)
                .pause(9)
                .at(0.5, 64.0, 0.0).kill(ALICE, BOB);
        FightDto halfABlockApart = brawl.build();

        ReplayTimeline asAStep = timelineOf(halfABlockApart, BOB);
        ReplayTimeline asJitter = new MurderReplayTimelineFactory(
                () -> CONFIG,
                () -> new ReplayReconstructionConfig(1.0, 4.0, 50L, 0.05, 300L, 900L),
                new CannedPaths())
                .createTimeline(investigationOf(halfABlockApart, BOB)).join();

        ReplayActorTrack stepped = asAStep.getTrack(BOB);
        assertThat(stepped).isNotNull();
        assertThat(stepped.getKeyframes())
                .extracting(ReplayKeyframe::getTimeMs)
                .as("half a block at 4.3 b/s is a 116ms step, so the hold sits at 10000 - 116")
                .containsExactly(0L, 9_884L, 10_000L);

        ReplayActorTrack drifted = asJitter.getTrack(BOB);
        assertThat(drifted).isNotNull();
        assertThat(drifted.getKeyframes())
                .extracting(ReplayKeyframe::getTimeMs)
                .as("called jitter, the gap earns no departure at all: the two recorded moments only")
                .containsExactly(0L, 10_000L);
    }

    @Test
    @DisplayName("an attack writes keyframes on its two participants and on nobody else")
    void anAttackTouchesExactlyTwoTracks() {
        // The whole movement model in one assertion. A fight holds every hit between everyone it
        // ever drew in, so an actor that reacts to an exchange it was not part of is the replay's
        // version of naming a bystander as a suspect - and it used to, by shadowing the victim.
        // Now an attack is testimony about exactly two people: whoever swung and whoever was hit.
        FightDto brawl = fight()
                .at(18.5, 71.0, -6.25).melee(ALICE, BOB)   // t=0:    ALICE and BOB, not CARL
                .at(26.25, 71.0, 3.5).melee(BOB, CARL)     // t=1000: BOB and CARL, not ALICE
                .at(33.0, 71.0, 11.75).kill(ALICE, BOB)    // t=2000
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        // Read off the keyframes that carry effects: an entrance and a hold are movement, not
        // testimony, and they are deliberately effect-free so they can be told apart from one.
        assertThat(effectTimesOf(timeline, ALICE))
                .as("ALICE swings at t=0 and kills at t=2000; BOB's quarrel with CARL is not hers")
                .containsExactly(0L, 2_000L);
        assertThat(effectTimesOf(timeline, CARL))
                .as("CARL is struck once, at t=1000; ALICE's hits on BOB never reach him")
                .containsExactly(1_000L);
        assertThat(effectTimesOf(timeline, BOB))
                .as("BOB is on one end of all three: struck, swinging, struck dead")
                .containsExactly(0L, 1_000L, 2_000L);
        for (ReplayActorTrack track : timeline.getTracks()) {
            assertStrictlyAscending(track);
        }
    }

    @Test
    @DisplayName("an actor with no attack of its own never walks on, however close to the case it stood")
    void anActorWithNoAttackOfItsOwnGetsNoTrack() {
        // DANA is one hop from the case: she fights CARL, and CARL is on stage because BOB struck
        // him. One hop is already too far. A track exists because its actor appears in an attack
        // this death explains, and there is no second rule left that could put anyone else on.
        FightDto brawl = fight()
                .at(-4.5, 66.0, 40.25).melee(BOB, CARL)     // t=0:    puts CARL in the case
                .at(-9.75, 66.0, 47.5).melee(DANA, CARL)    // t=1000: DANA and CARL, never BOB
                .at(2.25, 66.0, 35.0).kill(ALICE, BOB)      // t=2000
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        assertThat(actorsOf(timeline)).containsExactlyInAnyOrder(ALICE, BOB, CARL);
        assertThat(timeline.getTrack(DANA))
                .as("nothing propagates through CARL: DANA hit somebody on stage and stays off it")
                .isNull();
        assertThat(effectTimesOf(timeline, CARL))
                .as("CARL brings only the hit BOB landed on him; his own fight stays out of frame")
                .containsExactly(0L);
    }

    @Test
    @DisplayName("two actors walk at once: an actor's clock is its own, and nothing is serialised")
    void actorsWalkTheirOwnPathsConcurrently() {
        // Each actor is paced only against its own neighbouring keyframes, so two people crossing
        // ground in different corners of the same fight are underway at the same time - which is
        // what actually happened. Anything that took the actors in turn would have to invent an
        // order the recording never had, and hold the rest of the scene still while it did.
        Fights brawl = fight();
        brawl.at(-12.0, 71.0, 5.0).melee(BOB, ALICE)       // t=0:     ALICE recorded here
                .at(44.0, 71.0, -13.0).melee(BOB, CARL)    // t=1000:  CARL recorded elsewhere
                .pause(7)
                .at(6.0, 71.0, 29.0).melee(BOB, ALICE)     // t=9000:  30 blocks from ALICE's first
                .at(62.0, 71.0, 11.0).melee(BOB, CARL)     // t=10000: 30 blocks from CARL's first
                .at(7.5, 71.0, 30.25).kill(ALICE, BOB);    // t=11000

        ReplayTimeline timeline = timelineOf(brawl.build(), BOB);

        long[] aliceWalk = longestWalk(timeline, ALICE);
        long[] carlWalk = longestWalk(timeline, CARL);
        long overlapFrom = Math.max(aliceWalk[0], carlWalk[0]);
        long overlapUntil = Math.min(aliceWalk[1], carlWalk[1]);
        assertThat(overlapFrom)
                .as("ALICE is underway %s..%s and CARL %s..%s - the two intervals genuinely overlap",
                        aliceWalk[0], aliceWalk[1], carlWalk[0], carlWalk[1])
                .isLessThan(overlapUntil);

        // And the overlap is real motion on both tracks at one instant, not merely two intervals
        // that share numbers: sample the middle of it and find each of them between their ends.
        long shared = (overlapFrom + overlapUntil) / 2;
        ReplayActorTrack alice = timeline.getTrack(ALICE);
        ReplayActorTrack carl = timeline.getTrack(CARL);
        assertThat(alice).isNotNull();
        assertThat(carl).isNotNull();
        assertThat(alice.poseAt(shared).getX())
                .as("ALICE is mid-crossing at %sms", shared)
                .isStrictlyBetween(-12.0, 6.0);
        assertThat(carl.poseAt(shared).getX())
                .as("and CARL is mid-crossing at the same millisecond, half a map away")
                .isStrictlyBetween(44.0, 62.0);
        for (ReplayActorTrack track : timeline.getTracks()) {
            assertStrictlyAscending(track);
        }
    }

    @Test
    @DisplayName("an actor walks on from the entrance distance, arriving exactly on its first attack")
    void anActorWalksOnBeforeItsFirstAttack() {
        // Nobody exists on stage before their first recorded moment. Left alone, an actor would
        // either stand from the first frame in a place the recording never put it, or blink into
        // being mid-fight - which a detective would read as evidence of a teleport. So it is set
        // down the configured distance off, at its own angle, and walks in to land exactly on the
        // moment that actually happened. The walk is never allowed to move the moment.
        Fights brawl = fight();
        brawl.at(-31.75, 69.0, 12.5).melee(ALICE, BOB)   // t=0
                .pause(4)
                .melee(CARL, BOB)                        // t=5000: CARL's first recorded moment
                .kill(ALICE, BOB);                       // t=6000

        ReplayTimeline timeline = timelineOf(brawl.build(), BOB);

        ReplayActorTrack carl = timeline.getTrack(CARL);
        assertThat(carl).isNotNull();
        assertThat(carl.getKeyframes()).hasSize(2);
        ReplayKeyframe entrance = carl.getKeyframes().getFirst();
        ReplayKeyframe swing = carl.getKeyframes().get(1);

        assertThat(swing.getTimeMs()).isEqualTo(5_000L);
        assertThat(swing.getEffects()).containsExactly(ReplayKeyframeEffect.SWING);
        assertThat(entrance.getTimeMs())
                .as("4 blocks at the 4.3 b/s walk pace is the lead the walk-on needs")
                .isEqualTo(5_000L - WALK_IN_MS);
        assertThat(Math.hypot(entrance.getX() - swing.getX(), entrance.getZ() - swing.getZ()))
                .as("exactly the configured entrance distance, measured horizontally")
                .isCloseTo(4.0, within(1.0E-9));
        double angleRadians = Math.toRadians(Math.floorMod(CARL.hashCode(), 360));
        assertThat(entrance.getX())
                .as("the bearing is derived from the actor's identity, so it is stable across builds")
                .isCloseTo(swing.getX() + Math.cos(angleRadians) * 4.0, within(1.0E-9));
        assertThat(entrance.getZ()).isCloseTo(swing.getZ() + Math.sin(angleRadians) * 4.0, within(1.0E-9));
        assertThat(entrance.getY())
                .as("a walk-on is level ground: an entrance must never read as a fall")
                .isEqualTo(swing.getY());
        assertThat(entrance.getEffects())
                .as("walking on is posture, not testimony: no swing, no flinch")
                .isEmpty();
        assertThat(entrance.isTeleportArrival())
                .as("they walk; a snap here would look like the recording held a teleport")
                .isFalse();
        assertThat(entrance.getHeldItemBytes())
                .as("they arrive already holding what the attack records in their hand")
                .isEqualTo(Fights.swordBytes());
        assertThat(entrance.getYaw()).isEqualTo(swing.getYaw());
        assertThat(entrance.getPitch()).isEqualTo(swing.getPitch());
    }

    @Test
    @DisplayName("no room for a walk-on means no walk-on: an entrance never pushes an attack late")
    void theEntranceIsSkippedWhenThereIsNoRoomForIt() {
        // With no lead-in the opening attack sits on millisecond zero, and the only way to give it
        // an entrance would be to move it. The recording wins: the clamp drops the entrance rather
        // than shift a moment that happened. Everyone arriving later still gets one.
        Fights brawl = fight();
        brawl.at(55.25, 72.0, -18.75).melee(CARL, BOB)   // t=0:    nothing in front of it at all
                .kill(ALICE, BOB);                       // t=1000: room enough for ALICE to walk on

        ReplayTimeline timeline = timelineOf(brawl.build(), BOB);

        ReplayActorTrack carl = timeline.getTrack(CARL);
        assertThat(carl).isNotNull();
        ReplayKeyframe carlOpens = carl.getKeyframes().getFirst();
        assertThat(carlOpens.getTimeMs()).isZero();
        assertThat(carlOpens.getEffects())
                .as("CARL's track opens on the swing itself - there was nowhere to put an entrance")
                .containsExactly(ReplayKeyframeEffect.SWING);

        ReplayActorTrack alice = timeline.getTrack(ALICE);
        assertThat(alice).isNotNull();
        ReplayKeyframe aliceOpens = alice.getKeyframes().getFirst();
        assertThat(aliceOpens.getTimeMs())
                .as("ALICE's first moment is a second in, which is more than the walk-on needs")
                .isEqualTo(1_000L - WALK_IN_MS);
        assertThat(aliceOpens.getEffects()).isEmpty();
    }

    @Test
    @DisplayName("a miss swings the attacker's arm but leaves the victim unflinching")
    void aMissDoesNotHurtTheVictim() {
        FightDto brawl = fight().at(7.5, 70.0, 33.25)
                .miss(CARL, BOB)
                .kill(ALICE, BOB)
                .build();

        ReplayTimeline timeline = timelineOf(brawl, BOB);

        ReplayKeyframe swing = firstSwing(timeline, CARL);
        assertThat(swing.getEffects()).contains(ReplayKeyframeEffect.SWING);

        ReplayActorTrack bob = timeline.getTrack(BOB);
        assertThat(bob).isNotNull();
        assertThat(bob.getKeyframes().get(0).getEffects())
                .as("an arrow in the dirt near you is recorded, but you never flinched")
                .doesNotContain(ReplayKeyframeEffect.HURT);
        assertThat(bob.getKeyframes().get(1).getEffects())
                .containsExactlyInAnyOrder(ReplayKeyframeEffect.HURT, ReplayKeyframeEffect.DEATH);
    }

    private static ReplayTimeline timelineOf(FightDto fight, UUID victimId) {
        return factory(new CannedPaths()).createTimeline(investigationOf(fight, victimId)).join();
    }

    private static MurderReplayTimelineFactory factory(PathfindingService paths) {
        return new MurderReplayTimelineFactory(() -> CONFIG, () -> RECONSTRUCTION, paths);
    }

    private static MurderInvestigation investigationOf(FightDto fight, UUID victimId) {
        MurderVictim victim = mock(MurderVictim.class);
        when(victim.getUniqueIdentifier()).thenReturn(victimId);
        MurderInvestigation investigation = mock(MurderInvestigation.class);
        when(investigation.getVictim()).thenReturn(victim);
        when(investigation.getFight()).thenReturn(fight);
        return investigation;
    }

    private static List<UUID> actorsOf(ReplayTimeline timeline) {
        return timeline.getTracks().stream().map(ReplayActorTrack::getActorUniqueIdentifier).toList();
    }

    /**
     * An actor's first swing, found by its effect rather than by index. A track no longer opens on
     * a recorded moment - an actor that arrives after the script has started walks on first - so an
     * index would silently start asserting about the entrance keyframe instead.
     */
    private static ReplayKeyframe firstSwing(ReplayTimeline timeline, UUID actorId) {
        return trackOf(timeline, actorId).getKeyframes().stream()
                .filter(keyframe -> keyframe.getEffects().contains(ReplayKeyframeEffect.SWING))
                .findFirst()
                .orElseThrow();
    }

    /**
     * When an actor does something the recording actually holds. Movement keyframes - the entrance
     * that walks an actor on, the hold that stages a departure - are deliberately effect-free, so
     * this separates the two lists a track mixes: what happened, and how the actor got there.
     */
    private static List<Long> effectTimesOf(ReplayTimeline timeline, UUID actorId) {
        return trackOf(timeline, actorId).getKeyframes().stream()
                .filter(keyframe -> !keyframe.getEffects().isEmpty())
                .map(ReplayKeyframe::getTimeMs)
                .toList();
    }

    /**
     * The instants an actor departs on and arrives from its longest single movement - the window it
     * is genuinely underway. Read off the produced timeline rather than computed from the fixture,
     * so a claim about two actors moving at once is a claim about what the factory built.
     */
    private static long[] longestWalk(ReplayTimeline timeline, UUID actorId) {
        List<ReplayKeyframe> keyframes = trackOf(timeline, actorId).getKeyframes();
        long[] longest = {0L, 0L};
        double furthest = -1.0;
        for (int index = 1; index < keyframes.size(); index++) {
            ReplayKeyframe from = keyframes.get(index - 1);
            ReplayKeyframe to = keyframes.get(index);
            double covered = Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ());
            if (covered > furthest) {
                furthest = covered;
                longest = new long[]{from.getTimeMs(), to.getTimeMs()};
            }
        }
        return longest;
    }

    private static ReplayActorTrack trackOf(ReplayTimeline timeline, UUID actorId) {
        ReplayActorTrack track = timeline.getTrack(actorId);
        assertThat(track).as("expected a track for %s", Players.nameOf(actorId)).isNotNull();
        return track;
    }

    private static void assertStrictlyAscending(ReplayActorTrack track) {
        List<Long> times = track.getKeyframes().stream().map(ReplayKeyframe::getTimeMs).toList();
        assertThat(times).isSorted().doesNotHaveDuplicates();
    }

    /**
     * A pathfinder answering one canned route for every request, so the walk-insertion rules are
     * testable without a server or a real search.
     */
    private static final class CannedPaths implements PathfindingService {

        private List<Location> canned = List.of();
        private int requests;

        @Override
        public @NotNull CompletableFuture<List<Location>> findPath(@NotNull Location from, @NotNull Location to) {
            requests++;
            return CompletableFuture.completedFuture(List.copyOf(canned));
        }
    }

    /**
     * The production factory with its world seam pinned: no server runs under this suite, so
     * Bukkit cannot answer for the world, and without one every gap would skip pathfinding.
     */
    private static class WorldPinnedFactory extends MurderReplayTimelineFactory {

        private final World world;

        WorldPinnedFactory(Supplier<ReplayConfig> config, PathfindingService paths, World world) {
            super(config, () -> RECONSTRUCTION, paths);
            this.world = world;
        }

        @Override
        @Nullable World resolveWorld(@NotNull UUID worldUniqueIdentifier) {
            return world;
        }
    }

    @Test
    @DisplayName("whoever launched the victim is not staged at the landing")
    void aHazardStagesNoAttacker() {
        // A hazard names an attacker, and an attacker who is not a shooter used to be stood a
        // sword's length from the victim, swinging. The fisher was at the foot of the cliff.
        FightDto launch = fight().at(40.5, 90.0, -12.5)
                .pull(ALICE, BOB)
                .at(44.5, 64.0, -12.5)
                .hazardKill(ALICE, BOB, Hazard.FALL, 18.0)
                .build();

        ReplayTimeline timeline = timelineOf(launch, BOB);

        assertThat(effectTimesOf(timeline, ALICE))
                .as("the pull is ALICE's only moment; the landing a second later is BOB's alone")
                .doesNotContain(1_000L);
        ReplayKeyframe landing = trackOf(timeline, BOB).getKeyframes().getLast();
        assertThat(landing.getTimeMs()).isEqualTo(1_000L);
        assertThat(landing.getY()).isEqualTo(64.0);
        assertThat(landing.getEffects()).contains(ReplayKeyframeEffect.HURT, ReplayKeyframeEffect.DEATH);
    }
}
