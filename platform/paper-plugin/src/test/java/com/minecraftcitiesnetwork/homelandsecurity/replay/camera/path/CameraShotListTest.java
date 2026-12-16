package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayActorTrackImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayKeyframeImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayTimelineImp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.Assertions;


/**
 * The composition rules of the ideal ride, before the world has its say. These tests are the
 * specification of the shot grammar: camera, victim and attacker collinear in the horizontal plane
 * with the victim in the middle, the camera at the configured distance and height behind them; the
 * victim watched from the held angle once nobody attacks next; the death site watched past the
 * death moment.
 */
class CameraShotListTest {

    private static final UUID VICTIM = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID ATTACKER = UUID.fromString("66666666-7777-8888-9999-aaaaaaaaaaaa");
    private static final UUID WORLD = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");

    /**
     * A still duel: the victim stands at (10, 64, 10) for the whole fight and dies at 8000; the
     * attacker stands ten blocks north at (10, 64, 20) and swings at 6000. Still on purpose - a
     * moving actor would fold interpolation into every expectation below.
     */
    private static ReplayTimeline stillDuel() {
        ReplayActorTrackImp victim = new ReplayActorTrackImp(VICTIM, List.of(
                keyframe(0L, 10.0D, 64.0D, 10.0D, Set.of()),
                keyframe(8_000L, 10.0D, 64.0D, 10.0D, Set.of(ReplayKeyframeEffect.DEATH))));
        ReplayActorTrackImp attacker = new ReplayActorTrackImp(ATTACKER, List.of(
                keyframe(0L, 10.0D, 64.0D, 20.0D, Set.of()),
                keyframe(6_000L, 10.0D, 64.0D, 20.0D, Set.of(ReplayKeyframeEffect.SWING))));
        return new ReplayTimelineImp(8_000L, WORLD, List.of(victim, attacker));
    }

    private static ReplayKeyframeImp keyframe(long timeMs, double x, double y, double z, Set<ReplayKeyframeEffect> effects) {
        return new ReplayKeyframeImp(timeMs, x, y, z, 0.0f, 0.0f, new byte[0], false, effects);
    }

    private static List<CameraSample> composed(ReplayTimeline timeline, CameraPathSettings config) {
        return CameraShotList.compose(timeline,
                timeline.getTrack(VICTIM).orElseThrow(), 8_000L, config);
    }

    @Test
    @DisplayName("the camera stands behind the victim, collinear with victim and attacker")
    void composesTheCollinearShot() {
        CameraPathSettings config = new CameraDials().frameIntervalMillis(1_000).build();

        List<CameraSample> samples = composed(stillDuel(), config);
        CameraSample beforeTheSwing = samples.stream().filter(sample -> sample.timeMs() == 2_000L)
                .findFirst().orElseThrow();

        // The attacker stands north of the victim (+Z), so the far side of the victim is due
        // south: six blocks along the same line, at the victim's feet plus the height offset.
        Assertions.assertThat(beforeTheSwing.position().x()).isCloseTo(10.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheSwing.position().y()).isCloseTo(65.8D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheSwing.position().z()).isCloseTo(4.0D, Assertions.within(1.0E-9D));
        // Watching the attacker at their focus height - through the victim.
        Assertions.assertThat(beforeTheSwing.focus().x()).isCloseTo(10.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheSwing.focus().y()).isCloseTo(65.62D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheSwing.focus().z()).isCloseTo(20.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheSwing.watchedActor()).contains(ATTACKER);
        Assertions.assertThat(beforeTheSwing.kind()).isEqualTo(CameraSample.Kind.ATTACKER);

        // Collinearity stated as geometry, not just as expected numbers: the horizontal cross
        // product vanishes and the camera and attacker sit on opposite sides of the victim.
        double toCameraX = beforeTheSwing.position().x() - 10.0D;
        double toCameraZ = beforeTheSwing.position().z() - 10.0D;
        double toAttackerX = 10.0D - 10.0D;
        double toAttackerZ = 20.0D - 10.0D;
        Assertions.assertThat(toCameraX * toAttackerZ - toCameraZ * toAttackerX).isCloseTo(0.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(toCameraX * toAttackerX + toCameraZ * toAttackerZ).isLessThan(0.0D);
    }

    @Test
    @DisplayName("after the last attack the camera watches the victim from the held angle")
    void holdsTheBearingOnceNobodyAttacksNext() {
        CameraPathSettings config = new CameraDials().frameIntervalMillis(1_000).transitionSeconds(1.5D).build();

        List<CameraSample> samples = composed(stillDuel(), config);
        // 7900? Sampling is on the interval grid; 7000 is 1000ms past the swing at 6000, still
        // mid-glide, so the settled expectation is read just before the death at 8000 instead.
        CameraSample settled = samples.stream().filter(sample -> sample.timeMs() == 8_000L)
                .findFirst().orElseThrow();

        // The death handoff at 8000 has progress zero, so this is still the held victim shot:
        // same south-side angle the attacker shot stood at, now watching the victim themself.
        Assertions.assertThat(settled.position().x()).isCloseTo(10.0D, Assertions.within(1.0E-6D));
        Assertions.assertThat(settled.position().z()).isCloseTo(4.0D, Assertions.within(1.0E-6D));
        Assertions.assertThat(settled.focus().x()).isCloseTo(10.0D, Assertions.within(1.0E-6D));
        Assertions.assertThat(settled.focus().z()).isCloseTo(10.0D, Assertions.within(1.0E-6D));
        Assertions.assertThat(settled.kind()).isEqualTo(CameraSample.Kind.DEATH);
        Assertions.assertThat(settled.watchedActor()).contains(VICTIM);
    }

    @Test
    @DisplayName("a fight with no attacks watches the victim from behind their facing")
    void watchesTheVictimWhenNobodyEverAttacks() {
        // Yaw 0 faces +Z, so behind the victim is due -Z of them.
        ReplayActorTrackImp victim = new ReplayActorTrackImp(VICTIM, List.of(
                keyframe(0L, 30.0D, 70.0D, 30.0D, Set.of()),
                keyframe(4_000L, 30.0D, 70.0D, 30.0D, Set.of(ReplayKeyframeEffect.DEATH))));
        ReplayTimeline timeline = new ReplayTimelineImp(4_000L, WORLD, List.of(victim));
        CameraPathSettings config = new CameraDials().frameIntervalMillis(1_000).build();

        List<CameraSample> samples = CameraShotList.compose(timeline, victim, 4_000L, config);
        CameraSample opening = samples.getFirst();

        Assertions.assertThat(opening.timeMs()).isZero();
        Assertions.assertThat(opening.kind()).isEqualTo(CameraSample.Kind.VICTIM);
        Assertions.assertThat(opening.position().x()).isCloseTo(30.0D, Assertions.within(1.0E-6D));
        Assertions.assertThat(opening.position().z()).isCloseTo(24.0D, Assertions.within(1.0E-6D));
        Assertions.assertThat(opening.focus().x()).isCloseTo(30.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(opening.focus().z()).isCloseTo(30.0D, Assertions.within(1.0E-9D));
    }

    @Test
    @DisplayName("samples run from zero to the very end, strictly ascending")
    void samplesTheWholeClock() {
        CameraPathSettings config = new CameraDials().frameIntervalMillis(1_500).build();

        List<CameraSample> samples = composed(stillDuel(), config);

        Assertions.assertThat(samples.getFirst().timeMs()).isZero();
        Assertions.assertThat(samples.getLast().timeMs()).isEqualTo(8_000L);
        for (int index = 1; index < samples.size(); index++) {
            Assertions.assertThat(samples.get(index).timeMs()).isGreaterThan(samples.get(index - 1).timeMs());
        }
    }

    @Test
    @DisplayName("a victim about to strike is framed the same way: victim in the middle, eyes on the struck")
    void framesTheVictimsOwnStrikeByTheSameLineRule() {
        // The victim swings at somebody who never fights back: CARL stands due south and only ever
        // flinches. The line rule must hold with the roles reversed - camera north of the victim,
        // victim in the middle, watching CARL - not fall back to circling the victim.
        UUID struck = UUID.fromString("bbbbbbbb-cccc-dddd-eeee-ffffffffffff");
        ReplayActorTrackImp victim = new ReplayActorTrackImp(VICTIM, List.of(
                keyframe(0L, 10.0D, 64.0D, 10.0D, Set.of()),
                keyframe(3_000L, 10.0D, 64.0D, 10.0D, Set.of(ReplayKeyframeEffect.SWING)),
                keyframe(8_000L, 10.0D, 64.0D, 10.0D, Set.of(ReplayKeyframeEffect.DEATH))));
        ReplayActorTrackImp struckTrack = new ReplayActorTrackImp(struck, List.of(
                keyframe(0L, 10.0D, 64.0D, 0.0D, Set.of()),
                keyframe(3_000L, 10.0D, 64.0D, 0.0D, Set.of(ReplayKeyframeEffect.HURT))));
        ReplayTimeline timeline = new ReplayTimelineImp(8_000L, WORLD, List.of(victim, struckTrack));
        CameraPathSettings config = new CameraDials().frameIntervalMillis(1_000).build();

        List<CameraSample> samples = CameraShotList.compose(timeline, victim, 8_000L, config);
        CameraSample beforeTheStrike = samples.stream().filter(sample -> sample.timeMs() == 1_000L)
                .findFirst().orElseThrow();

        // CARL is south of the victim (-Z), so the far side is due north: six blocks up the line.
        Assertions.assertThat(beforeTheStrike.kind()).isEqualTo(CameraSample.Kind.TARGET);
        Assertions.assertThat(beforeTheStrike.watchedActor()).contains(struck);
        Assertions.assertThat(beforeTheStrike.position().x()).isCloseTo(10.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheStrike.position().y()).isCloseTo(65.8D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheStrike.position().z()).isCloseTo(16.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheStrike.focus().x()).isCloseTo(10.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheStrike.focus().y()).isCloseTo(65.62D, Assertions.within(1.0E-9D));
        Assertions.assertThat(beforeTheStrike.focus().z()).isCloseTo(0.0D, Assertions.within(1.0E-9D));

        // The same geometry statement the attacker shot makes: collinear, opposite sides.
        double toCameraZ = beforeTheStrike.position().z() - 10.0D;
        double toStruckZ = 0.0D - 10.0D;
        Assertions.assertThat(toCameraZ * toStruckZ).isLessThan(0.0D);
    }

    @Test
    @DisplayName("a victim strike that hits nobody keeps the shot on the victim")
    void aMissedVictimStrikeFallsBackToWatchingTheVictim() {
        // Same swing, but no HURT anywhere inside the pairing window: a miss. There is nobody to
        // put on the far end of the line, and inventing one would aim the camera at thin air.
        ReplayActorTrackImp victim = new ReplayActorTrackImp(VICTIM, List.of(
                keyframe(0L, 10.0D, 64.0D, 10.0D, Set.of()),
                keyframe(3_000L, 10.0D, 64.0D, 10.0D, Set.of(ReplayKeyframeEffect.SWING)),
                keyframe(8_000L, 10.0D, 64.0D, 10.0D, Set.of(ReplayKeyframeEffect.DEATH))));
        ReplayTimeline timeline = new ReplayTimelineImp(8_000L, WORLD, List.of(victim));
        CameraPathSettings config = new CameraDials().frameIntervalMillis(1_000).build();

        List<CameraSample> samples = CameraShotList.compose(timeline, victim, 8_000L, config);
        CameraSample opening = samples.getFirst();

        Assertions.assertThat(opening.kind()).isEqualTo(CameraSample.Kind.VICTIM);
        Assertions.assertThat(opening.watchedActor()).contains(VICTIM);
    }
}
