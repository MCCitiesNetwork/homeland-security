package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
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
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);

        Optional<HazardBlame.Contact> charged = blame.charge(Players.BOB, Hazard.FALL, 60L, RULE);

        Assertions.assertThat(charged).isPresent();
        Assertions.assertThat(charged.get().attacker()).isEqualTo(Players.ALICE);
        Assertions.assertThat(charged.get().causeBytes()).as("the rod is what the case shows as the weapon").isEqualTo(ROD);
    }

    @Test
    @DisplayName("the landing is charged whether the fall damage or the tick task sees it first")
    void theLandingIsChargedEitherSideOfTheTickTask() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 60L, RULE);

        Assertions.assertThat(chargedTo(Hazard.FALL, 60L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("knocked straight into lava without leaving the ground: whoever knocked them")
    void aHazardThatStartsAtOnceIsCharged() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, ON_THE_GROUND, 1L, RULE);

        Assertions.assertThat(chargedTo(Hazard.LAVA, 15L)).isEqualTo(Players.ALICE);
    }

    // ---- which way they were sent ----

    @Test
    @DisplayName("knocked north and in lava two blocks north a moment later: whoever knocked them")
    void lavaWhereThePushPutThemIsCharged() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 0L, 10.0D, 10.0D, 0.0D, -0.4D);
        blame.seenAt(Players.BOB, 10.0D, 8.0D);

        Assertions.assertThat(chargedTo(Hazard.LAVA, 15L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("knocked north, then walks two blocks south into lava inside the second: nobody")
    void lavaTheyWentBackIntoIsTheirOwn() {
        // The time alone says knocked in. Where they ended up says they went there themselves.
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 0L, 10.0D, 10.0D, 0.0D, -0.4D);
        blame.seenAt(Players.BOB, 10.0D, 12.0D);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.LAVA, 15L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("knocked north and in lava off to the side: still whoever knocked them")
    void sidewaysIsNotAgainst() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 0L, 10.0D, 10.0D, 0.0D, -0.4D);
        blame.seenAt(Players.BOB, 13.0D, 9.5D);

        Assertions.assertThat(chargedTo(Hazard.LAVA, 15L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("hit while standing in a fire and barely moved: where they are says nothing, so the time decides")
    void barelyMovedIsJudgedOnTime() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 0L, 10.0D, 10.0D, 0.0D, -0.4D);
        blame.seenAt(Players.BOB, 10.0D, 10.3D);

        Assertions.assertThat(chargedTo(Hazard.FIRE, 15L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a blast from straight below has no direction along the ground: the time decides")
    void aPushStraightUpHasNoDirection() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 0L, 10.0D, 10.0D, 0.01D, 0.0D);
        blame.seenAt(Players.BOB, 7.0D, 10.0D);

        Assertions.assertThat(chargedTo(Hazard.CACTUS, 15L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a hit whose direction nobody said is judged on time, as it always was")
    void noPushKnown() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.seenAt(Players.BOB, 10.0D, 12.0D);

        Assertions.assertThat(chargedTo(Hazard.LAVA, 15L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("knocked north, then runs south off a ledge inside the second: the fall is their own")
    void aJumpTheOtherWayIsTheirOwn() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 0L, 10.0D, 10.0D, 0.0D, -0.4D);
        blame.seenAt(Players.BOB, 10.0D, 12.0D);
        blame.observe(Players.BOB, IN_THE_AIR, 15L, RULE);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.FALL, 60L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("sent into the air and drifting back while falling: the landing is still whoever sent them")
    void aLandingIsNotJudgedByWhereItIs() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 0L, 10.0D, 10.0D, 0.0D, -0.4D);
        blame.seenAt(Players.BOB, 10.0D, 9.8D);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.seenAt(Players.BOB, 10.0D, 11.0D);
        blame.observe(Players.BOB, ON_THE_GROUND, 60L, RULE);

        Assertions.assertThat(chargedTo(Hazard.FALL, 60L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a push told on a later tick belongs to no hit, and is dropped")
    void aPushOfAnotherTickIsDropped() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.pushed(Players.BOB, 5L, 10.0D, 10.0D, 0.0D, -0.4D);
        blame.seenAt(Players.BOB, 10.0D, 12.0D);

        Assertions.assertThat(chargedTo(Hazard.LAVA, 15L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("tapped, then walks into lava three seconds later: nobody")
    void aHazardTheyWalkedIntoLaterIsTheirOwn() {
        // What the short start is for. With one flat five-second window BOB could take a tap and
        // jump into lava to have ALICE charged with his murder.
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.LAVA, 60L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("knocked into lava and burns to death four seconds later: whoever knocked them in")
    void aHazardThatHasStartedGoesOnCounting() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);

        Assertions.assertThat(chargedTo(Hazard.LAVA, 10L)).isEqualTo(Players.ALICE);
        Assertions.assertThat(chargedTo(Hazard.LAVA, 40L)).isEqualTo(Players.ALICE);
        Assertions.assertThat(chargedTo(Hazard.FIRE, 80L))
                .as("out of the lava and still burning: the burning is the lava's doing")
                .isEqualTo(Players.ALICE);
        Assertions.assertThat(blame.charge(Players.BOB, Hazard.FIRE, 101L, RULE))
                .as("past the five seconds")
                .isEmpty();
    }

    @Test
    @DisplayName("a different hazard has to start in time on its own account")
    void oneHazardStartingDoesNotLetAnotherInLate() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        Assertions.assertThat(chargedTo(Hazard.LAVA, 10L)).isEqualTo(Players.ALICE);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.CACTUS, 60L, RULE))
                .as("the lava was ALICE's doing; the cactus BOB found three seconds later was not")
                .isEmpty();
    }

    @Test
    @DisplayName("jumping off a cliff three seconds after a punch is their own fall")
    void leavingTheGroundLaterIsNotBeingLaunched() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        for (long tick = 1L; tick <= 59L; tick++) {
            blame.observe(Players.BOB, ON_THE_GROUND, tick, RULE);
        }
        blame.observe(Players.BOB, IN_THE_AIR, 60L, RULE);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.FALL, 90L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("a player whose client is slow to report leaving the ground is still followed")
    void aLateLiftOffIsStillALaunch() {
        // The server learns where a player is from their client. For the first ticks after the
        // pull it still has them standing where they were.
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, ON_THE_GROUND, 1L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 2L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 3L, RULE);
        blame.observe(Players.BOB, IN_THE_AIR, 4L, RULE);

        Assertions.assertThat(chargedTo(Hazard.FALL, 70L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a fall into the void is charged until the fall has gone on too long")
    void aFallThatNeverLandsIsCapped() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);

        Assertions.assertThat(chargedTo(Hazard.VOID, 200L)).isEqualTo(Players.ALICE);
        Assertions.assertThat(blame.charge(Players.BOB, Hazard.VOID, 201L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("hit again while standing: the fall belongs to whoever hit them last")
    void aLaterHitOnTheGroundReplacesAnEarlierOne() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.contact(Players.BOB, Players.CARL, ROD, 5L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 7L, RULE);

        Assertions.assertThat(chargedTo(Hazard.FALL, 40L)).isEqualTo(Players.CARL);
    }

    @Test
    @DisplayName("tapped on the way down: the fall still belongs to whoever launched them")
    void aHitInTheAirDoesNotTakeTheFall() {
        // Otherwise half a heart in mid-air took the killing from whoever threw them off the cliff.
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.contact(Players.BOB, Players.CARL, SWORD, 10L, Lawfulness.CRIME, 0);

        Assertions.assertThat(chargedTo(Hazard.FALL, 40L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("once they have landed, the next hit starts afresh")
    void aHitAfterLandingStartsAfresh() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 30L, RULE);
        blame.contact(Players.BOB, Players.CARL, SWORD, 35L, Lawfulness.CRIME, 0);

        Assertions.assertThat(chargedTo(Hazard.LAVA, 40L)).isEqualTo(Players.CARL);
    }

    @Test
    @DisplayName("a creature's hit, their own wind charge, an ender pearl: what follows is nobody's")
    void beingMovedBySomethingElseWipesTheSlate() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);

        blame.interrupted(Players.BOB);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.FALL, 40L, RULE)).isEmpty();
        Assertions.assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("launching yourself is nobody's doing, even just after being hit")
    void launchingYourselfIsYourOwnFlight() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);

        blame.contact(Players.BOB, Players.BOB, ROD, 5L, Lawfulness.CRIME, 0);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.FALL, 10L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("landed safely, then a hazard within a second of landing: still the launcher's")
    void aHazardRightAfterLandingIsCharged() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 40L, RULE);

        Assertions.assertThat(chargedTo(Hazard.CACTUS, 55L))
                .as("thrown onto a cactus: counted from the landing, not from the pull two seconds before")
                .isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("landed safely, then a hazard two seconds after landing: nobody")
    void aHazardLongAfterLandingIsTheirOwn() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 40L, RULE);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.CACTUS, 80L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("thrown onto the lip of a ledge and straight off it again is one fall")
    void oneBounceIsTheSameFall() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 20L, RULE);
        blame.observe(Players.BOB, IN_THE_AIR, 30L, RULE);

        Assertions.assertThat(chargedTo(Hazard.FALL, 90L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("hopping all the way to a cliff does not keep a punch alive")
    void aSecondBounceIsTheirOwnJump() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 10L, RULE);
        blame.observe(Players.BOB, IN_THE_AIR, 15L, RULE);
        blame.observe(Players.BOB, ON_THE_GROUND, 25L, RULE);
        blame.observe(Players.BOB, IN_THE_AIR, 30L, RULE);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.FALL, 60L, RULE)).isEmpty();
    }

    @Test
    @DisplayName("with the rule switched off, a hazard is nobody's doing")
    void switchedOffNothingIsCharged() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, HazardRule.OFF);

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.FALL, 10L, HazardRule.OFF)).isEmpty();
        Assertions.assertThat(blame.followed()).as("and nobody is followed for nothing").isEmpty();
    }

    @Test
    @DisplayName("nobody is followed once nothing could still be charged")
    void followingEndsWhenNothingCanBeCharged() {
        blame.contact(Players.BOB, Players.ALICE, SWORD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, ON_THE_GROUND, 20L, RULE);
        Assertions.assertThat(blame.followed()).containsExactly(Players.BOB);

        blame.observe(Players.BOB, ON_THE_GROUND, 21L, RULE);

        Assertions.assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("somebody in the air is followed until the fall has gone on too long")
    void aFlightIsFollowedUntilTheCap() {
        blame.contact(Players.BOB, Players.ALICE, ROD, 0L, Lawfulness.CRIME, 0);
        blame.observe(Players.BOB, IN_THE_AIR, 3L, RULE);
        blame.observe(Players.BOB, IN_THE_AIR, 200L, RULE);
        Assertions.assertThat(blame.followed()).containsExactly(Players.BOB);

        blame.observe(Players.BOB, IN_THE_AIR, 201L, RULE);

        Assertions.assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("the item is copied, so nothing changing the caller's array changes the record")
    void theItemBytesAreCopied() {
        byte[] rod = ROD.clone();
        blame.contact(Players.BOB, Players.ALICE, rod, 0L, Lawfulness.CRIME, 0);
        rod[0] = 99;

        Assertions.assertThat(blame.charge(Players.BOB, Hazard.LAVA, 5L, RULE).orElseThrow().causeBytes()).isEqualTo(ROD);
    }

    private UUID chargedTo(Hazard hazard, long tick) {
        return blame.charge(Players.BOB, hazard, tick, RULE)
                .map(HazardBlame.Contact::attacker)
                .orElse(null);
    }

    @Test
    @DisplayName("what a contact was made with is its own copy, and two alike are equal")
    void aContactHoldsItsOwnBytes() {
        byte[] rod = ROD.clone();
        HazardBlame.Contact contact = new HazardBlame.Contact(Players.ALICE, rod, 5L, Lawfulness.CRIME, 0);
        rod[0] = 99;
        contact.causeBytes()[1] = 99;

        Assertions.assertThat(contact.causeBytes()).containsExactly(ROD);
        Assertions.assertThat(contact).isEqualTo(new HazardBlame.Contact(Players.ALICE, ROD.clone(), 5L, Lawfulness.CRIME, 0))
                .hasSameHashCodeAs(new HazardBlame.Contact(Players.ALICE, ROD.clone(), 5L, Lawfulness.CRIME, 0));
    }
}
