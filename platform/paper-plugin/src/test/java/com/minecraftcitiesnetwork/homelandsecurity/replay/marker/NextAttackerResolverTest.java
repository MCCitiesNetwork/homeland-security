package com.minecraftcitiesnetwork.homelandsecurity.replay.marker;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.replay.marker.NextAttackerResolver.AttackMoment;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayActorTrackImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayKeyframeImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayProjectileShotImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayTimelineImp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.Assertions;


/**
 * The next-attacker lookup that drives the moving 'Next to attack' marker line: nearest attack
 * strictly ahead of the playhead, where ahead follows the playback direction.
 */
class NextAttackerResolverTest {

    private static final UUID KILLER = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID ACCOMPLICE = UUID.fromString("66666666-7777-8888-9999-aaaaaaaaaaaa");
    private static final UUID VICTIM = UUID.fromString("bbbbbbbb-cccc-dddd-eeee-ffffffffffff");

    /**
     * Distinct instants, none at zero: killer swings at 7250 and 19750, accomplice at 11500.
     * Deliberately handed to the constructor out of order - callers owe no ordering.
     */
    private static NextAttackerResolver resolver() {
        return new NextAttackerResolver(List.of(
                new AttackMoment(19750L, KILLER),
                new AttackMoment(7250L, KILLER),
                new AttackMoment(11500L, ACCOMPLICE)
        ));
    }

    @Nested
    @DisplayName("going forward")
    class GoingForward {

        @Test
        @DisplayName("picks the nearest future attack")
        void picksTheNearestFutureAttack() {
            Assertions.assertThat(resolver().nextAttacker(9100L, PlaybackDirection.FORWARD)).contains(ACCOMPLICE);
        }

        @Test
        @DisplayName("at an attack's exact instant, that attack is firing now, not next")
        void exactInstantIsNotAhead() {
            Assertions.assertThat(resolver().nextAttacker(11500L, PlaybackDirection.FORWARD)).contains(KILLER);
        }

        @Test
        @DisplayName("after the last attack there is nobody next")
        void nobodyAfterTheLastAttack() {
            Assertions.assertThat(resolver().nextAttacker(19750L, PlaybackDirection.FORWARD)).isEmpty();
            Assertions.assertThat(resolver().nextAttacker(25300L, PlaybackDirection.FORWARD)).isEmpty();
        }
    }

    @Nested
    @DisplayName("going in reverse")
    class GoingInReverse {

        @Test
        @DisplayName("picks the nearest past attack - the one the playhead is backing into")
        void picksTheNearestPastAttack() {
            Assertions.assertThat(resolver().nextAttacker(13200L, PlaybackDirection.REVERSE)).contains(ACCOMPLICE);
        }

        @Test
        @DisplayName("at an attack's exact instant, that attack is firing now, not next")
        void exactInstantIsNotAhead() {
            Assertions.assertThat(resolver().nextAttacker(11500L, PlaybackDirection.REVERSE)).contains(KILLER);
        }

        @Test
        @DisplayName("before the first attack there is nobody next")
        void nobodyBeforeTheFirstAttack() {
            Assertions.assertThat(resolver().nextAttacker(7250L, PlaybackDirection.REVERSE)).isEmpty();
            Assertions.assertThat(resolver().nextAttacker(4900L, PlaybackDirection.REVERSE)).isEmpty();
        }
    }

    @Test
    @DisplayName("a fight with no attacks answers empty both ways")
    void noAttacksAnswersNull() {
        NextAttackerResolver empty = new NextAttackerResolver(List.of());
        Assertions.assertThat(empty.nextAttacker(8300L, PlaybackDirection.FORWARD)).isEmpty();
        Assertions.assertThat(empty.nextAttacker(8300L, PlaybackDirection.REVERSE)).isEmpty();
    }

    @Nested
    @DisplayName("the last attack of an actor")
    class TheLastAttackOfAnActor {

        @Test
        @DisplayName("is the latest of that actor's own moments, not the fight's")
        void isTheLatestOfThatActorsOwnMoments() {
            // The killer swings twice; the answer must be 19750 and not the 7250 that comes first
            // in the sorted list, nor the accomplice's 11500.
            Assertions.assertThat(resolver().lastAttackTimeMs(KILLER)).hasValue(19750L);
            Assertions.assertThat(resolver().lastAttackTimeMs(ACCOMPLICE)).hasValue(11500L);
        }

        @Test
        @DisplayName("is empty for an actor that never attacks - being attacked still moves them")
        void isEmptyForAnActorThatNeverAttacks() {
            Assertions.assertThat(resolver().lastAttackTimeMs(VICTIM)).isEmpty();
        }

        @Test
        @DisplayName("is empty for every actor in a fight with no attacks at all")
        void isEmptyWhenThereAreNoAttacks() {
            Assertions.assertThat(new NextAttackerResolver(List.of()).lastAttackTimeMs(KILLER)).isEmpty();
        }
    }

    @Nested
    @DisplayName("built from a timeline")
    class BuiltFromATimeline {

        /**
         * Production track shapes, per the fixture rule: the killer swings at 6400, the victim
         * swings back at 9800, the accomplice launches a projectile at 14600, the victim dies at
         * 17300. HURT and DEATH keyframes are present and must not count as attacks.
         */
        private ReplayTimeline timeline() {
            ReplayActorTrackImp killerTrack = new ReplayActorTrackImp(KILLER, List.of(
                    keyframe(2100L, Set.of(), false),
                    keyframe(6400L, Set.of(ReplayKeyframeEffect.SWING), false)
            ));
            ReplayActorTrackImp victimTrack = new ReplayActorTrackImp(VICTIM, List.of(
                    keyframe(3700L, Set.of(ReplayKeyframeEffect.HURT), false),
                    keyframe(9800L, Set.of(ReplayKeyframeEffect.SWING), false),
                    keyframe(17300L, Set.of(ReplayKeyframeEffect.DEATH), false)
            ));
            ReplayActorTrackImp accompliceTrack = new ReplayActorTrackImp(ACCOMPLICE, List.of(
                    keyframe(14600L, Set.of(ReplayKeyframeEffect.PROJECTILE_LAUNCH), true)
            ));
            return new ReplayTimelineImp(
                    21500L,
                    UUID.fromString("01234567-89ab-cdef-0123-456789abcdef"),
                    List.of(killerTrack, victimTrack, accompliceTrack));
        }

        private ReplayKeyframeImp keyframe(long timeMs, Set<ReplayKeyframeEffect> effects, boolean projectile) {
            if (projectile) {
                return new ReplayKeyframeImp(
                        timeMs,
                        102.5D, 64.25D, -37.75D,
                        41.5f, 8.25f,
                        new byte[0],
                        false,
                        effects,
                        new ReplayProjectileShotImp(new byte[]{9, 4}, 108.5D, 65.5D, -44.25D, 13));
            }
            return new ReplayKeyframeImp(
                    timeMs,
                    102.5D, 64.25D, -37.75D,
                    41.5f, 8.25f,
                    new byte[0],
                    false,
                    effects);
        }

        @Test
        @DisplayName("collects swings and projectile launches from every track")
        void collectsAttacksFromEveryTrack() {
            NextAttackerResolver resolver = NextAttackerResolver.fromTimeline(timeline());

            Assertions.assertThat(resolver.nextAttacker(0L, PlaybackDirection.FORWARD)).contains(KILLER);
            Assertions.assertThat(resolver.nextAttacker(6400L, PlaybackDirection.FORWARD)).contains(VICTIM);
            Assertions.assertThat(resolver.nextAttacker(9800L, PlaybackDirection.FORWARD)).contains(ACCOMPLICE);
        }

        @Test
        @DisplayName("the victim's own swings count - a victim who fought back attacks next too")
        void victimsOwnAttacksCount() {
            NextAttackerResolver resolver = NextAttackerResolver.fromTimeline(timeline());

            Assertions.assertThat(resolver.nextAttacker(8200L, PlaybackDirection.FORWARD)).contains(VICTIM);
            Assertions.assertThat(resolver.nextAttacker(12900L, PlaybackDirection.REVERSE)).contains(VICTIM);
        }

        @Test
        @DisplayName("the last attack per actor comes off the same scan")
        void theLastAttackPerActorComesOffTheSameScan() {
            NextAttackerResolver resolver = NextAttackerResolver.fromTimeline(timeline());

            Assertions.assertThat(resolver.lastAttackTimeMs(KILLER)).hasValue(6400L);
            // The victim's DEATH at 17300 is not an attack, so their last one is the swing back.
            Assertions.assertThat(resolver.lastAttackTimeMs(VICTIM)).hasValue(9800L);
            Assertions.assertThat(resolver.lastAttackTimeMs(ACCOMPLICE)).hasValue(14600L);
        }

        @Test
        @DisplayName("HURT and DEATH keyframes are not attacks")
        void hurtAndDeathAreNotAttacks() {
            NextAttackerResolver resolver = NextAttackerResolver.fromTimeline(timeline());

            // Past the projectile launch nothing remains ahead - the DEATH at 17300 must not
            // read as the victim attacking next.
            Assertions.assertThat(resolver.nextAttacker(14600L, PlaybackDirection.FORWARD)).isEmpty();
            // Before the killer's swing nothing lies behind - the HURT at 3700 must not read as
            // the victim attacking next in reverse.
            Assertions.assertThat(resolver.nextAttacker(6400L, PlaybackDirection.REVERSE)).isEmpty();
        }
    }
}
