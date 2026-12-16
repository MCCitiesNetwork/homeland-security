package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.Assertions;


/**
 * Who a missed shot was aimed at. This decides who gets drawn into a fight, so every row of the
 * table in the plan is a case here.
 */
class ShotIntentTest {

    private static final ShotIntentRule RULE = ShotIntentRule.DEFAULT;

    @Test
    @DisplayName("a bullet that whistles past somebody and stops thirty blocks on was aimed at them")
    void aShotPastSomebodyIsAimedAtThem() {
        List<NearMiss> found = ShotIntent.candidates(
                Crowds.downRange(Players.ALICE, 40.0D, 1L), Crowds.one(Players.BOB, 10.0D, 0.8D), RULE);

        Assertions.assertThat(found).extracting(NearMiss::victim).containsExactly(Players.BOB);
        NearMiss miss = found.getFirst();
        Assertions.assertThat(miss.alongBlocks()).isCloseTo(10.0D, Assertions.within(0.01D));
        Assertions.assertThat(miss.missBlocks()).isCloseTo(0.5D, Assertions.within(0.01D)); // 0.8 across, hitbox half-width 0.3
        Assertions.assertThat(miss.closestZ()).isCloseTo(Crowds.MUZZLE_Z + 10.0D, Assertions.within(0.01D));
    }

    /** One tick of an arrow's flight: {@code length} blocks, beginning {@code flown} blocks from the bow. */
    private static ShotSegment stretch(double flown, double length) {
        return new ShotSegment(Players.ALICE, Players.OVERWORLD,
                Crowds.MUZZLE_X, Crowds.MUZZLE_Y, Crowds.MUZZLE_Z + flown,
                Crowds.MUZZLE_X, Crowds.MUZZLE_Y, Crowds.MUZZLE_Z + flown + length, 1L, false, flown, ShotDetails.NONE);
    }

    @Test
    @DisplayName("an arrow passing somebody early in a later tick of its flight is still a miss, measured from the bow")
    void aLaterStretchIsMeasuredFromTheBow() {
        // Bob is 8.4 blocks from the bow. The arrow's third tick of flight begins at 8: he is
        // 0.4 into it, inside what used to be read as the blind block in front of a muzzle.
        List<NearMiss> found = ShotIntent.candidates(stretch(8.0D, 3.0D), Crowds.one(Players.BOB, 8.4D, 0.8D), RULE);

        Assertions.assertThat(found).extracting(NearMiss::victim).containsExactly(Players.BOB);
        Assertions.assertThat(found.getFirst().alongBlocks()).isCloseTo(8.4D, Assertions.within(0.01D));
    }

    @Test
    @DisplayName("each stretch of a flight answers for what it covers, so nobody is counted by two")
    void aStretchDoesNotReachBehindItself() {
        // Bob is 7.6 from the bow: the stretch that ended at 8 had him, not the one that begins there.
        Assertions.assertThat(ShotIntent.candidates(stretch(8.0D, 3.0D), Crowds.one(Players.BOB, 7.6D, 0.8D), RULE)).isEmpty();
        Assertions.assertThat(ShotIntent.candidates(stretch(5.0D, 3.0D), Crowds.one(Players.BOB, 7.6D, 0.8D), RULE))
                .extracting(NearMiss::victim).containsExactly(Players.BOB);
    }

    @Test
    @DisplayName("something slower than a block a tick can still be a miss")
    void aSlowProjectileCanStillMiss() {
        Assertions.assertThat(ShotIntent.candidates(stretch(6.0D, 0.6D), Crowds.one(Players.BOB, 6.3D, 0.8D), RULE))
                .extracting(NearMiss::victim).containsExactly(Players.BOB);
    }

    @Test
    @DisplayName("firing away from somebody standing four blocks off is not a shot at them")
    void firingAwayFromSomebodyIsNotAShotAtThem() {
        // Bob is four blocks behind the muzzle. Under the old six-block impact rule a shot into
        // a wall two blocks ahead would have credited him.
        Assertions.assertThat(ShotIntent.candidates(
                Crowds.downRange(Players.ALICE, 2.0D, 1L), Crowds.one(Players.BOB, -4.0D, 0.0D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("a friend at the shooter's side is not a target")
    void aFriendAtTheShootersSideIsNotATarget() {
        Assertions.assertThat(ShotIntent.candidates(
                Crowds.downRange(Players.ALICE, 40.0D, 1L), Crowds.one(Players.BOB, 0.5D, 0.9D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("somebody on the aim line behind glass was not shot at: the bullet stopped first")
    void aPlayerBeyondWhereTheBulletStoppedIsNotATarget() {
        Assertions.assertThat(ShotIntent.candidates(
                Crowds.downRange(Players.ALICE, 8.0D, 1L), Crowds.one(Players.BOB, 12.0D, 0.0D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("a bullet over the head still counts when it is within the near-miss radius")
    void aShotOverTheHeadCountsWithinTheRadius() {
        // Bob's hitbox tops out at feet + 1.8; the muzzle line runs at eye height 1.62. Raise the
        // shot by a block: the gap to the top of the hitbox is 0.82, inside 1.5.
        ShotSegment high = new ShotSegment(Players.ALICE, Players.OVERWORLD, Crowds.MUZZLE_X, Crowds.MUZZLE_Y + 1.0D, Crowds.MUZZLE_Z,
                Crowds.MUZZLE_X, Crowds.MUZZLE_Y + 1.0D, Crowds.MUZZLE_Z + 40.0D, 1L);
        List<NearMiss> found = ShotIntent.candidates(high, Crowds.one(Players.BOB, 10.0D, 0.0D), RULE);

        Assertions.assertThat(found).extracting(NearMiss::victim).containsExactly(Players.BOB);
        Assertions.assertThat(found.getFirst().missBlocks()).isCloseTo(Crowds.MUZZLE_Y + 1.0D - (Crowds.FEET_Y + ShotIntent.HEIGHT), Assertions.within(0.01D));
    }

    @Test
    @DisplayName("a bullet that would have gone through them scores a miss of zero")
    void aShotThroughTheHitboxScoresZero() {
        List<NearMiss> found = ShotIntent.candidates(
                Crowds.downRange(Players.ALICE, 40.0D, 1L), Crowds.one(Players.BOB, 10.0D, 0.0D), RULE);

        Assertions.assertThat(found.getFirst().missBlocks()).isZero();
    }

    @Test
    void somebodyWellOffTheLineWasNotShotAt() {
        Assertions.assertThat(ShotIntent.candidates(
                Crowds.downRange(Players.ALICE, 40.0D, 1L), Crowds.one(Players.BOB, 10.0D, 3.0D), RULE)).isEmpty();
    }

    @Test
    void theShooterIsNeverTheirOwnTarget() {
        PlayerSnapshot shooterOnTheLine = PlayerSnapshot.builder(1L)
                .add(Players.ALICE, Players.OVERWORLD, Crowds.MUZZLE_X, Crowds.FEET_Y, Crowds.MUZZLE_Z + 5.0D)
                .build();
        Assertions.assertThat(ShotIntent.candidates(Crowds.downRange(Players.ALICE, 40.0D, 1L), shooterOnTheLine, RULE)).isEmpty();
    }

    @Test
    @DisplayName("the same coordinates in another world are not on the line")
    void anotherWorldIsNeverOnTheLine() {
        PlayerSnapshot nether = PlayerSnapshot.builder(1L)
                .add(Players.BOB, Players.NETHER, Crowds.MUZZLE_X, Crowds.FEET_Y, Crowds.MUZZLE_Z + 10.0D)
                .build();
        Assertions.assertThat(ShotIntent.candidates(Crowds.downRange(Players.ALICE, 40.0D, 1L), nether, RULE)).isEmpty();
    }

    @Test
    void aShotWithNoLengthHitsNobody() {
        ShotSegment nowhere = new ShotSegment(Players.ALICE, Players.OVERWORLD, Crowds.MUZZLE_X, Crowds.MUZZLE_Y, Crowds.MUZZLE_Z,
                Crowds.MUZZLE_X, Crowds.MUZZLE_Y, Crowds.MUZZLE_Z, 1L);
        Assertions.assertThat(ShotIntent.candidates(nowhere, Crowds.one(Players.BOB, 0.0D, 0.0D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("a burst into a crowd lists everyone on the line, nearest to it first")
    void aCrowdOnTheLineIsOrderedByHowCloseThePathCame() {
        PlayerSnapshot crowd = PlayerSnapshot.builder(1L)
                .add(Players.BOB, Players.OVERWORLD, Crowds.MUZZLE_X + 1.2D, Crowds.FEET_Y, Crowds.MUZZLE_Z + 8.0D)
                .add(Players.CARL, Players.OVERWORLD, Crowds.MUZZLE_X + 0.4D, Crowds.FEET_Y, Crowds.MUZZLE_Z + 20.0D)
                .build();
        List<NearMiss> found = ShotIntent.candidates(Crowds.downRange(Players.ALICE, 40.0D, 1L), crowd, RULE);

        Assertions.assertThat(found).extracting(NearMiss::victim).containsExactly(Players.CARL, Players.BOB);
    }

    @Test
    @DisplayName("whoever the shooter is already fighting wins over whoever the shot passed closest to")
    void theExistingOpponentIsPreferred() {
        List<NearMiss> ordered = List.of(
                new NearMiss(Players.CARL, 20.0D, 0.1D, 0, 0, 0),
                new NearMiss(Players.BOB, 8.0D, 0.9D, 0, 0, 0));

        Optional<NearMiss> chosen = ShotIntent.choose(ordered, Players.BOB::equals);

        Assertions.assertThat(chosen).map(NearMiss::victim).contains(Players.BOB);
    }

    @Test
    void withNobodyAlreadyFightingTheNearestToThePathIsChosen() {
        List<NearMiss> ordered = List.of(
                new NearMiss(Players.CARL, 20.0D, 0.1D, 0, 0, 0),
                new NearMiss(Players.BOB, 8.0D, 0.9D, 0, 0, 0));

        Assertions.assertThat(ShotIntent.choose(ordered, _ -> false)).map(NearMiss::victim).contains(Players.CARL);
        Assertions.assertThat(ShotIntent.choose(List.of(), _ -> true)).isEmpty();
    }

    @Test
    void distanceToTheHitboxIsZeroInsideAndTheGapOutside() {
        UUID ignored = Players.BOB;
        Assertions.assertThat(ignored).isNotNull();
        Assertions.assertThat(ShotIntent.distanceToHitbox(0, 1, 0, 0, 0, 0)).isZero();
        Assertions.assertThat(ShotIntent.distanceToHitbox(1.3D, 1, 0, 0, 0, 0)).isCloseTo(1.0D, Assertions.within(1e-9));
        Assertions.assertThat(ShotIntent.distanceToHitbox(0, 2.8D, 0, 0, 0, 0)).isCloseTo(1.0D, Assertions.within(1e-9));
        Assertions.assertThat(ShotIntent.distanceToHitbox(0, -1, 0, 0, 0, 0)).isCloseTo(1.0D, Assertions.within(1e-9));
    }
}
