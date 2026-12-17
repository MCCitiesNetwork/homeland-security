package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

/** Which hits open an exchange: every one but a duel's, and an old lawful hit by whether it went both ways. */
class OpenersTest {

    @Test
    @DisplayName("a crime, a hit on somebody who consented and a hit in a place that makes no case open an exchange; a duel's does not")
    void byReason() {
        Assertions.assertThat(Openers.BY_REASON.opens(hit(Lawfulness.CRIME))).isTrue();
        Assertions.assertThat(Openers.BY_REASON.opens(hit(Lawfulness.CONSENT))).isTrue();
        Assertions.assertThat(Openers.BY_REASON.opens(hit(Lawfulness.PLACE))).isTrue();
        Assertions.assertThat(Openers.BY_REASON.opens(hit(Lawfulness.DUEL))).isFalse();
        Assertions.assertThat(Openers.BY_REASON.opens(hit(Lawfulness.UNKNOWN)))
                .as("a live fight holds no hit stored before the reason; one would read as one-sided")
                .isTrue();
    }

    @Test
    @DisplayName("a lawful hit stored before the reason opens an exchange when only one side landed one, and not when both did")
    void unknownByPair() {
        List<AttackDto> oneWay = Fights.fight()
                .unknownHitFor(Players.ALICE, Players.BOB, 4.0D)
                .melee(Players.BOB, Players.ALICE)
                .build().attacks().stream().toList();
        Assertions.assertThat(Openers.of(oneWay).opens(oneWay.get(0))).as("one-sided reads as consent").isTrue();

        List<AttackDto> bothWays = Fights.fight()
                .unknownHitFor(Players.ALICE, Players.BOB, 4.0D)
                .unknownHitFor(Players.BOB, Players.ALICE, 4.0D)
                .build().attacks().stream().toList();
        Openers openers = Openers.of(bothWays);
        Assertions.assertThat(openers.opens(bothWays.get(0))).as("both ways reads as a duel").isFalse();
        Assertions.assertThat(openers.opens(bothWays.get(1))).isFalse();
    }

    @Test
    @DisplayName("the rule for a live fight notes nothing")
    void byReasonNotesNothing() {
        Assertions.assertThatThrownBy(() -> Openers.BY_REASON.note(hit(Lawfulness.UNKNOWN)))
                .isInstanceOf(IllegalStateException.class);
    }

    private static AttackDto hit(Lawfulness why) {
        return Fights.fight().lawfulAttackFor(Players.ALICE, Players.BOB, 4.0D, why).build().attacks().stream().findFirst().orElseThrow();
    }
}
