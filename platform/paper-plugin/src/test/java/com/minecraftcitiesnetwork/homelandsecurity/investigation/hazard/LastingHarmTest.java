package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.LastingHarm.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/**
 * Harm that goes on after the hit that began it: a burn, withering, poison. Each time it hurts
 * somebody there is no attacker on the damage, so whose it is has to be remembered from when it was
 * applied. Ticks throughout: twenty to a second.
 */
class LastingHarmTest {

    private static final byte[] SWORD = {1, 2, 3};

    private final LastingHarm harm = new LastingHarm();

    @Test
    @DisplayName("set alight for eight seconds: every second of the burn is whoever lit it")
    void aBurnIsWhoeverLitIt() {
        // Fire Aspect II. Measured from the hit, the last three seconds were nobody's, and a
        // duellist who died in them died outside the duel.
        harm.applied(Players.BOB, Kind.BURN, Players.ALICE, SWORD, 0L, 0L, 160L, Lawfulness.CRIME);

        for (long tick = 20L; tick <= 160L; tick += 20L) {
            Assertions.assertThat(chargedTo(Kind.BURN, tick)).as("burning at tick %s", tick).isEqualTo(Players.ALICE);
        }
    }

    @Test
    @DisplayName("fire long after the burn would have gone out is nobody's")
    void aBurnEndsWhenItWouldHaveGoneOut() {
        harm.applied(Players.BOB, Kind.BURN, Players.ALICE, SWORD, 0L, 0L, 80L, Lawfulness.CRIME);

        Assertions.assertThat(harm.charge(Players.BOB, Kind.BURN, 200L)).isEmpty();
    }

    @Test
    @DisplayName("a burn that was put out is over, though its time had not run")
    void aBurnThatWasPutOutIsOver() {
        harm.applied(Players.BOB, Kind.BURN, Players.ALICE, SWORD, 0L, 0L, 160L, Lawfulness.CRIME);

        harm.ended(Players.BOB, Kind.BURN);

        Assertions.assertThat(harm.charge(Players.BOB, Kind.BURN, 40L)).isEmpty();
    }

    @Test
    @DisplayName("whoever applied it last answers for it")
    void theLastToApplyItAnswers() {
        harm.applied(Players.BOB, Kind.WITHER, Players.ALICE, SWORD, 0L, 0L, 200L, Lawfulness.CRIME);
        harm.applied(Players.BOB, Kind.WITHER, Players.CARL, SWORD, 40L, 40L, 200L, Lawfulness.CRIME);

        Assertions.assertThat(chargedTo(Kind.WITHER, 80L)).isEqualTo(Players.CARL);
    }

    @Test
    @DisplayName("each kind is its own: a burn says nothing about poison")
    void eachKindIsItsOwn() {
        harm.applied(Players.BOB, Kind.BURN, Players.ALICE, SWORD, 0L, 0L, 160L, Lawfulness.CRIME);

        Assertions.assertThat(harm.charge(Players.BOB, Kind.POISON, 20L)).isEmpty();
        Assertions.assertThat(chargedTo(Kind.BURN, 20L)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("it is as lawful as it was when it was applied, whatever has changed since")
    void itKeepsWhetherItWasLawful() {
        harm.applied(Players.BOB, Kind.BURN, Players.ALICE, SWORD, 0L, 0L, 160L, Lawfulness.DUEL);

        Assertions.assertThat(harm.charge(Players.BOB, Kind.BURN, 140L)).hasValueSatisfying(applied ->
                Assertions.assertThat(applied.lawfulness()).as("a duel that ran out while they burned").isEqualTo(Lawfulness.DUEL));
    }

    @Test
    @DisplayName("somebody who died or left is forgotten")
    void theDeadAreForgotten() {
        harm.applied(Players.BOB, Kind.BURN, Players.ALICE, SWORD, 0L, 0L, 160L, Lawfulness.CRIME);

        harm.forget(Players.BOB);

        Assertions.assertThat(harm.charge(Players.BOB, Kind.BURN, 20L)).isEmpty();
    }

    @Test
    @DisplayName("the damage type says which kind it was: burning, withering, and poison as plain magic")
    void theDamageTypeSaysTheKind() {
        Assertions.assertThat(Kind.ofDamageType("on_fire")).contains(Kind.BURN);
        Assertions.assertThat(Kind.ofDamageType("wither")).contains(Kind.WITHER);
        Assertions.assertThat(Kind.ofDamageType("magic")).contains(Kind.POISON);
        Assertions.assertThat(Kind.ofDamageType("in_fire")).as("standing in fire is not a burn somebody lit").isEmpty();
        Assertions.assertThat(Kind.ofDamageType("fall")).isEmpty();
    }

    private UUID chargedTo(Kind kind, long tick) {
        return harm.charge(Players.BOB, kind, tick).map(LastingHarm.Applied::attacker).orElse(null);
    }

    @Test
    @DisplayName("what it was applied with is its own copy, and two alike are equal")
    void appliedHoldsItsOwnBytes() {
        byte[] sword = SWORD.clone();
        LastingHarm.Applied applied = new LastingHarm.Applied(Players.ALICE, sword, 0L, 160L, Lawfulness.CRIME, OptionalInt.empty());
        sword[0] = 99;
        applied.causeBytes()[1] = 99;

        Assertions.assertThat(applied.causeBytes()).containsExactly(SWORD);
        Assertions.assertThat(applied).isEqualTo(new LastingHarm.Applied(Players.ALICE, SWORD.clone(), 0L, 160L, Lawfulness.CRIME, OptionalInt.empty()))
                .hasSameHashCodeAs(new LastingHarm.Applied(Players.ALICE, SWORD.clone(), 0L, 160L, Lawfulness.CRIME, OptionalInt.empty()));
    }
}
