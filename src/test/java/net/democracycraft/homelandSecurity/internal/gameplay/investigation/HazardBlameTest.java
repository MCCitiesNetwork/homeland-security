package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

/**
 * Whose doing a hazard is. This decides who is charged with a killing that the world finished, so
 * every line of the rule the server agreed to has a case here.
 * <p>
 * Ticks throughout. The shipped rule is one second (20) for something to begin, five (100) for it
 * to go on counting, ten (200) for a fall.
 */
class HazardBlameTest {

    private static final HazardRule RULE = HazardRule.DEFAULT;
    private static final byte[] ROD = {10, 11, 12};
    private static final byte[] SWORD = {1, 2, 3};

    private static final boolean ON_THE_GROUND = true;
    private static final boolean IN_THE_AIR = false;

    private final HazardBlame blame = new HazardBlame();

    @Test
    @DisplayName("launched with a fishing rod and killed by the landing: the fisher")
    void theLandingAfterALaunchIsTheLaunchers() {
        // The bug report. The rod deals nothing, the fall had nobody behind it, and the kill went
        // to whoever had punched BOB last.
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);

        Optional<HazardBlame.Contact> charged = blame.charge(BOB, Hazard.FALL, 60L, RULE);

        assertThat(charged).isPresent();
        assertThat(charged.get().attacker()).isEqualTo(ALICE);
        assertThat(charged.get().causeBytes()).as("the rod is what the case shows as the weapon").isEqualTo(ROD);
    }

    @Test
    @DisplayName("the landing is charged whether the fall damage or the tick task sees it first")
    void theLandingIsChargedEitherSideOfTheTickTask() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 60L, RULE);

        assertThat(chargedTo(Hazard.FALL, 60L)).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("knocked straight into lava without leaving the ground: whoever knocked them")
    void aHazardThatStartsAtOnceIsCharged() {
        blame.contact(BOB, ALICE, SWORD, 0L);
        blame.observe(BOB, ON_THE_GROUND, 1L, RULE);

        assertThat(chargedTo(Hazard.LAVA, 15L)).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("tapped, then walks into lava three seconds later: nobody")
    void aHazardTheyWalkedIntoLaterIsTheirOwn() {
        // What the short start is for. With one flat five-second window BOB could take a tap and
        // jump into lava to have ALICE charged with his murder.
        blame.contact(BOB, ALICE, SWORD, 0L);

        assertThat(blame.charge(BOB, Hazard.LAVA, 60L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("knocked into lava and burns to death four seconds later: whoever knocked them in")
    void aHazardThatHasStartedGoesOnCounting() {
        blame.contact(BOB, ALICE, SWORD, 0L);

        assertThat(chargedTo(Hazard.LAVA, 10L)).isEqualTo(ALICE);
        assertThat(chargedTo(Hazard.LAVA, 40L)).isEqualTo(ALICE);
        assertThat(chargedTo(Hazard.FIRE, 80L))
                .as("out of the lava and still burning: the burning is the lava's doing")
                .isEqualTo(ALICE);
        assertThat(blame.charge(BOB, Hazard.FIRE, 101L, RULE))
                .as("past the five seconds")
                .isEmpty();
    }

    @Test
    @DisplayName("a different hazard has to start in time on its own account")
    void oneHazardStartingDoesNotLetAnotherInLate() {
        blame.contact(BOB, ALICE, SWORD, 0L);
        assertThat(chargedTo(Hazard.LAVA, 10L)).isEqualTo(ALICE);

        assertThat(blame.charge(BOB, Hazard.CACTUS, 60L, RULE))
                .as("the lava was ALICE's doing; the cactus BOB found three seconds later was not")
                .isEmpty();
    }

    @Test
    @DisplayName("jumping off a cliff three seconds after a punch is their own fall")
    void leavingTheGroundLaterIsNotBeingLaunched() {
        blame.contact(BOB, ALICE, SWORD, 0L);
        for (long tick = 1L; tick <= 59L; tick++) {
            blame.observe(BOB, ON_THE_GROUND, tick, RULE);
        }
        blame.observe(BOB, IN_THE_AIR, 60L, RULE);

        assertThat(blame.charge(BOB, Hazard.FALL, 90L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("a player whose client is slow to report leaving the ground is still followed")
    void aLateLiftOffIsStillALaunch() {
        // The server learns where a player is from their client. For the first ticks after the
        // pull it still has them standing where they were.
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, ON_THE_GROUND, 1L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 2L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 3L, RULE);
        blame.observe(BOB, IN_THE_AIR, 4L, RULE);

        assertThat(chargedTo(Hazard.FALL, 70L)).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("a fall into the void is charged until the fall has gone on too long")
    void aFallThatNeverLandsIsCapped() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);

        assertThat(chargedTo(Hazard.VOID, 200L)).isEqualTo(ALICE);
        assertThat(blame.charge(BOB, Hazard.VOID, 201L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("hit again while standing: the fall belongs to whoever hit them last")
    void aLaterHitOnTheGroundReplacesAnEarlierOne() {
        blame.contact(BOB, ALICE, SWORD, 0L);
        blame.contact(BOB, CARL, ROD, 5L);
        blame.observe(BOB, IN_THE_AIR, 7L, RULE);

        assertThat(chargedTo(Hazard.FALL, 40L)).isEqualTo(CARL);
    }

    @Test
    @DisplayName("tapped on the way down: the fall still belongs to whoever launched them")
    void aHitInTheAirDoesNotTakeTheFall() {
        // Otherwise half a heart in mid-air took the killing from whoever threw them off the cliff.
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.contact(BOB, CARL, SWORD, 10L);

        assertThat(chargedTo(Hazard.FALL, 40L)).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("once they have landed, the next hit starts afresh")
    void aHitAfterLandingStartsAfresh() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 30L, RULE);
        blame.contact(BOB, CARL, SWORD, 35L);

        assertThat(chargedTo(Hazard.LAVA, 40L)).isEqualTo(CARL);
    }

    @Test
    @DisplayName("a creature's hit, their own wind charge, an ender pearl: what follows is nobody's")
    void beingMovedBySomethingElseWipesTheSlate() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);

        blame.interrupted(BOB);

        assertThat(blame.charge(BOB, Hazard.FALL, 40L, RULE)).isEmpty();
        assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("launching yourself is nobody's doing, even just after being hit")
    void launchingYourselfIsYourOwnFlight() {
        blame.contact(BOB, ALICE, SWORD, 0L);

        blame.contact(BOB, BOB, ROD, 5L);

        assertThat(blame.charge(BOB, Hazard.FALL, 10L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("landed safely, then a hazard within a second of landing: still the launcher's")
    void aHazardRightAfterLandingIsCharged() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 40L, RULE);

        assertThat(chargedTo(Hazard.CACTUS, 55L))
                .as("thrown onto a cactus: counted from the landing, not from the pull two seconds before")
                .isEqualTo(ALICE);
    }

    @Test
    @DisplayName("landed safely, then a hazard two seconds after landing: nobody")
    void aHazardLongAfterLandingIsTheirOwn() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 40L, RULE);

        assertThat(blame.charge(BOB, Hazard.CACTUS, 80L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("thrown onto the lip of a ledge and straight off it again is one fall")
    void oneBounceIsTheSameFall() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 20L, RULE);
        blame.observe(BOB, IN_THE_AIR, 30L, RULE);

        assertThat(chargedTo(Hazard.FALL, 90L)).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("hopping all the way to a cliff does not keep a punch alive")
    void aSecondBounceIsTheirOwnJump() {
        blame.contact(BOB, ALICE, SWORD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 10L, RULE);
        blame.observe(BOB, IN_THE_AIR, 15L, RULE);
        blame.observe(BOB, ON_THE_GROUND, 25L, RULE);
        blame.observe(BOB, IN_THE_AIR, 30L, RULE);

        assertThat(blame.charge(BOB, Hazard.FALL, 60L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("what acts on a charge reads the one that was made, for that hazard, on that tick")
    void aChargeCanBeReadBackOnItsOwnTick() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        assertThat(blame.chargedOn(BOB, Hazard.FALL, 40L)).as("nothing charged yet").isEmpty();

        blame.charge(BOB, Hazard.FALL, 40L, RULE);

        assertThat(blame.chargedOn(BOB, Hazard.FALL, 40L)).contains(ALICE);
        assertThat(blame.chargedOn(BOB, Hazard.LAVA, 40L)).as("a different hazard").isEmpty();
        assertThat(blame.chargedOn(BOB, Hazard.FALL, 41L)).as("a later tick").isEmpty();
        assertThat(blame.chargedOn(CARL, Hazard.FALL, 40L)).as("somebody else").isEmpty();
    }

    @Test
    @DisplayName("a hazard that was not charged leaves no charge to act on")
    void anUnchargedHazardLeavesNothingToReadBack() {
        blame.contact(BOB, ALICE, SWORD, 0L);
        blame.charge(BOB, Hazard.LAVA, 60L, RULE);

        assertThat(blame.chargedOn(BOB, Hazard.LAVA, 60L)).isEmpty();
    }

    @Test
    @DisplayName("with the rule switched off, a hazard is nobody's doing")
    void switchedOffNothingIsCharged() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, HazardRule.OFF);

        assertThat(blame.charge(BOB, Hazard.FALL, 10L, HazardRule.OFF)).isEmpty();
        assertThat(blame.followed()).as("and nobody is followed for nothing").isEmpty();
    }

    @Test
    @DisplayName("nobody is followed once nothing could still be charged")
    void followingEndsWhenNothingCanBeCharged() {
        blame.contact(BOB, ALICE, SWORD, 0L);
        blame.observe(BOB, ON_THE_GROUND, 20L, RULE);
        assertThat(blame.followed()).containsExactly(BOB);

        blame.observe(BOB, ON_THE_GROUND, 21L, RULE);

        assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("somebody in the air is followed until the fall has gone on too long")
    void aFlightIsFollowedUntilTheCap() {
        blame.contact(BOB, ALICE, ROD, 0L);
        blame.observe(BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(BOB, IN_THE_AIR, 200L, RULE);
        assertThat(blame.followed()).containsExactly(BOB);

        blame.observe(BOB, IN_THE_AIR, 201L, RULE);

        assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("the item is copied, so nothing changing the caller's array changes the record")
    void theItemBytesAreCopied() {
        byte[] rod = ROD.clone();
        blame.contact(BOB, ALICE, rod, 0L);
        rod[0] = 99;

        assertThat(blame.charge(BOB, Hazard.LAVA, 5L, RULE).orElseThrow().causeBytes()).isEqualTo(ROD);
    }

    private UUID chargedTo(Hazard hazard, long tick) {
        return blame.charge(BOB, hazard, tick, RULE)
                .map(HazardBlame.Contact::attacker)
                .orElse(null);
    }
}
