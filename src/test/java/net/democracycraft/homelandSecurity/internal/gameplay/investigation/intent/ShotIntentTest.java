package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import net.democracycraft.homelandSecurity.fixtures.Players;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.Crowds.FEET_Y;
import static net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.Crowds.MUZZLE_X;
import static net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.Crowds.MUZZLE_Y;
import static net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.Crowds.MUZZLE_Z;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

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
                Crowds.downRange(ALICE, 40.0D, 1L), Crowds.one(BOB, 10.0D, 0.8D), RULE);

        assertThat(found).extracting(NearMiss::victim).containsExactly(BOB);
        NearMiss miss = found.getFirst();
        assertThat(miss.alongBlocks()).isCloseTo(10.0D, within(0.01D));
        assertThat(miss.missBlocks()).isCloseTo(0.5D, within(0.01D)); // 0.8 across, hitbox half-width 0.3
        assertThat(miss.closestZ()).isCloseTo(MUZZLE_Z + 10.0D, within(0.01D));
    }

    @Test
    @DisplayName("firing away from somebody standing four blocks off is not a shot at them")
    void firingAwayFromSomebodyIsNotAShotAtThem() {
        // Bob is four blocks behind the muzzle. Under the old six-block impact rule a shot into
        // a wall two blocks ahead would have credited him.
        assertThat(ShotIntent.candidates(
                Crowds.downRange(ALICE, 2.0D, 1L), Crowds.one(BOB, -4.0D, 0.0D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("a friend at the shooter's side is not a target")
    void aFriendAtTheShootersSideIsNotATarget() {
        assertThat(ShotIntent.candidates(
                Crowds.downRange(ALICE, 40.0D, 1L), Crowds.one(BOB, 0.5D, 0.9D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("somebody on the aim line behind glass was not shot at: the bullet stopped first")
    void aPlayerBeyondWhereTheBulletStoppedIsNotATarget() {
        assertThat(ShotIntent.candidates(
                Crowds.downRange(ALICE, 8.0D, 1L), Crowds.one(BOB, 12.0D, 0.0D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("a bullet over the head still counts when it is within the near-miss radius")
    void aShotOverTheHeadCountsWithinTheRadius() {
        // Bob's hitbox tops out at feet + 1.8; the muzzle line runs at eye height 1.62. Raise the
        // shot by a block: the gap to the top of the hitbox is 0.82, inside 1.5.
        ShotSegment high = new ShotSegment(ALICE, Players.OVERWORLD, MUZZLE_X, MUZZLE_Y + 1.0D, MUZZLE_Z,
                MUZZLE_X, MUZZLE_Y + 1.0D, MUZZLE_Z + 40.0D, 1L);
        List<NearMiss> found = ShotIntent.candidates(high, Crowds.one(BOB, 10.0D, 0.0D), RULE);

        assertThat(found).extracting(NearMiss::victim).containsExactly(BOB);
        assertThat(found.getFirst().missBlocks()).isCloseTo(MUZZLE_Y + 1.0D - (FEET_Y + ShotIntent.HEIGHT), within(0.01D));
    }

    @Test
    @DisplayName("a bullet that would have gone through them scores a miss of zero")
    void aShotThroughTheHitboxScoresZero() {
        List<NearMiss> found = ShotIntent.candidates(
                Crowds.downRange(ALICE, 40.0D, 1L), Crowds.one(BOB, 10.0D, 0.0D), RULE);

        assertThat(found.getFirst().missBlocks()).isZero();
    }

    @Test
    void somebodyWellOffTheLineWasNotShotAt() {
        assertThat(ShotIntent.candidates(
                Crowds.downRange(ALICE, 40.0D, 1L), Crowds.one(BOB, 10.0D, 3.0D), RULE)).isEmpty();
    }

    @Test
    void theShooterIsNeverTheirOwnTarget() {
        PlayerSnapshot shooterOnTheLine = PlayerSnapshot.builder(1L)
                .add(ALICE, Players.OVERWORLD, MUZZLE_X, FEET_Y, MUZZLE_Z + 5.0D)
                .build();
        assertThat(ShotIntent.candidates(Crowds.downRange(ALICE, 40.0D, 1L), shooterOnTheLine, RULE)).isEmpty();
    }

    @Test
    @DisplayName("the same coordinates in another world are not on the line")
    void anotherWorldIsNeverOnTheLine() {
        PlayerSnapshot nether = PlayerSnapshot.builder(1L)
                .add(BOB, Players.NETHER, MUZZLE_X, FEET_Y, MUZZLE_Z + 10.0D)
                .build();
        assertThat(ShotIntent.candidates(Crowds.downRange(ALICE, 40.0D, 1L), nether, RULE)).isEmpty();
    }

    @Test
    void aShotWithNoLengthHitsNobody() {
        ShotSegment nowhere = new ShotSegment(ALICE, Players.OVERWORLD, MUZZLE_X, MUZZLE_Y, MUZZLE_Z,
                MUZZLE_X, MUZZLE_Y, MUZZLE_Z, 1L);
        assertThat(ShotIntent.candidates(nowhere, Crowds.one(BOB, 0.0D, 0.0D), RULE)).isEmpty();
    }

    @Test
    @DisplayName("a burst into a crowd lists everyone on the line, nearest to it first")
    void aCrowdOnTheLineIsOrderedByHowCloseThePathCame() {
        PlayerSnapshot crowd = PlayerSnapshot.builder(1L)
                .add(BOB, Players.OVERWORLD, MUZZLE_X + 1.2D, FEET_Y, MUZZLE_Z + 8.0D)
                .add(CARL, Players.OVERWORLD, MUZZLE_X + 0.4D, FEET_Y, MUZZLE_Z + 20.0D)
                .build();
        List<NearMiss> found = ShotIntent.candidates(Crowds.downRange(ALICE, 40.0D, 1L), crowd, RULE);

        assertThat(found).extracting(NearMiss::victim).containsExactly(CARL, BOB);
    }

    @Test
    @DisplayName("whoever the shooter is already fighting wins over whoever the shot passed closest to")
    void theExistingOpponentIsPreferred() {
        List<NearMiss> ordered = List.of(
                new NearMiss(CARL, 20.0D, 0.1D, 0, 0, 0),
                new NearMiss(BOB, 8.0D, 0.9D, 0, 0, 0));

        Optional<NearMiss> chosen = ShotIntent.choose(ordered, BOB::equals);

        assertThat(chosen).map(NearMiss::victim).contains(BOB);
    }

    @Test
    void withNobodyAlreadyFightingTheNearestToThePathIsChosen() {
        List<NearMiss> ordered = List.of(
                new NearMiss(CARL, 20.0D, 0.1D, 0, 0, 0),
                new NearMiss(BOB, 8.0D, 0.9D, 0, 0, 0));

        assertThat(ShotIntent.choose(ordered, _ -> false)).map(NearMiss::victim).contains(CARL);
        assertThat(ShotIntent.choose(List.of(), _ -> true)).isEmpty();
    }

    @Test
    void distanceToTheHitboxIsZeroInsideAndTheGapOutside() {
        UUID ignored = BOB;
        assertThat(ignored).isNotNull();
        assertThat(ShotIntent.distanceToHitbox(0, 1, 0, 0, 0, 0)).isZero();
        assertThat(ShotIntent.distanceToHitbox(1.3D, 1, 0, 0, 0, 0)).isCloseTo(1.0D, within(1e-9));
        assertThat(ShotIntent.distanceToHitbox(0, 2.8D, 0, 0, 0, 0)).isCloseTo(1.0D, within(1e-9));
        assertThat(ShotIntent.distanceToHitbox(0, -1, 0, 0, 0, 0)).isCloseTo(1.0D, within(1e-9));
    }
}
