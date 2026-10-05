package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static net.democracycraft.homelandSecurity.fixtures.Players.EVE;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.fixtures.Fights;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Who a kill counts for. It has to be who the case names, or the kill limit and the case tell two
 * stories about one death.
 */
class KillCreditTest {

    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    /** Everyone answers for themselves. */
    private static final UnaryOperator<UUID> THEMSELVES = UnaryOperator.identity();

    /** A wolf, and the player it belongs to. */
    private static final UUID WOLF = UUID.nameUUIDFromBytes(new byte[] {'w', 'o', 'l', 'f'});

    @Test
    void oneKillerIsOneKill() {
        FightDto brawl = fight().melee(ALICE, BOB).kill(ALICE, BOB).build();

        KillCredit.Credit credit = KillCredit.read(brawl, BOB, RULE, THEMSELVES).orElseThrow();

        assertThat(credit.killers()).containsExactly(ALICE);
        assertThat(credit.killer()).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("two who each did their share both get the kill; the killing blow names the killer")
    void everyoneTheCaseNamesGetsTheKill() {
        // ALICE did forty percent and CARL sixty, and ALICE landed the last hit. The case names
        // both. Counting the kill for one of them let the other kill BOB again for nothing.
        FightDto brawl = fight()
                .meleeFor(CARL, BOB, 12.0)
                .meleeFor(ALICE, BOB, 4.0)
                .killFor(ALICE, BOB, 4.0)
                .build();

        KillCredit.Credit credit = KillCredit.read(brawl, BOB, RULE, THEMSELVES).orElseThrow();

        assertThat(credit.killers()).containsExactlyInAnyOrder(ALICE, CARL);
        assertThat(credit.killer()).as("whoever landed the blow, not whoever did the most").isEqualTo(ALICE);
        assertThat(credit.killers())
                .as("exactly who the case names")
                .containsExactlyInAnyOrderElementsOf(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE));
    }

    @Test
    @DisplayName("a tap that was no share of the killing is no kill")
    void aTapIsNotAKill() {
        FightDto brawl = fight()
                .meleeFor(CARL, BOB, 1.0)
                .meleeFor(ALICE, BOB, 10.0)
                .killFor(ALICE, BOB, 9.0)
                .build();

        assertThat(KillCredit.read(brawl, BOB, RULE, THEMSELVES).orElseThrow().killers()).containsExactly(ALICE);
    }

    @Test
    @DisplayName("launched to their death: the kill is the launcher's, not whoever tapped them in the air")
    void theLauncherGetsTheKill() {
        FightDto launch = fight()
                .pull(ALICE, BOB)
                .meleeFor(CARL, BOB, 1.0)
                .hazardKill(ALICE, BOB, Hazard.FALL, 18.0)
                .build();

        KillCredit.Credit credit = KillCredit.read(launch, BOB, RULE, THEMSELVES).orElseThrow();

        assertThat(credit.killers()).containsExactly(ALICE);
        assertThat(credit.killer()).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("punched, then a fall nobody sent them on: nobody's kill")
    void aFallNobodyCausedIsNobodysKill() {
        // The server's own killer is whoever hurt them in the last five seconds, so this was
        // ALICE's kill and nobody's murder.
        Fights recorded = fight().melee(ALICE, BOB).fall(BOB, 18.0);
        TimestampDto diedAt = TimestampDto.of(recorded.nextTimestampMs());
        FightDto brawl = recorded.build();
        KillingBlows.stamp(brawl, BOB, RULE, diedAt);

        Optional<KillCredit.Credit> credit = KillCredit.read(brawl, BOB, RULE, THEMSELVES);

        assertThat(credit).as("the record does say: nobody").isPresent();
        assertThat(credit.get().killers()).isEmpty();
        assertThat(credit.get().killer()).isNull();
    }

    @Test
    @DisplayName("killed by TNT or a creature: the record cannot say, and the server's killer stands")
    void anEntityWithNobodyBehindItIsLeftToTheServer() {
        FightDto blast = fight().melee(ALICE, BOB).mobKill(BOB, "TNT").build();

        assertThat(KillCredit.read(blast, BOB, RULE, THEMSELVES)).isEmpty();
    }

    @Test
    void aDeathTheFightDoesNotExplainIsLeftToTheServer() {
        assertThat(KillCredit.read(fight().melee(ALICE, BOB).build(), BOB, RULE, THEMSELVES)).isEmpty();
        assertThat(KillCredit.read(fight().build(), BOB, RULE, THEMSELVES)).isEmpty();
    }

    @Test
    @DisplayName("a pet's kill is its owner's, once")
    void aPetsKillIsItsOwners() {
        FightDto mauling = fight()
                .meleeFor(ALICE, BOB, 6.0)
                .meleeFor(WOLF, BOB, 6.0)
                .killFor(WOLF, BOB, 6.0)
                .build();

        KillCredit.Credit credit = KillCredit.read(mauling, BOB, RULE, ownedBy(ALICE)).orElseThrow();

        assertThat(credit.killers()).as("ALICE and her wolf are one player").containsExactly(ALICE);
        assertThat(credit.killer()).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("an owner killed by their own pet did not kill themselves")
    void anOwnerKilledByTheirOwnPet() {
        FightDto mauling = fight().melee(WOLF, BOB).kill(WOLF, BOB).build();

        KillCredit.Credit credit = KillCredit.read(mauling, BOB, RULE, ownedBy(BOB)).orElseThrow();

        assertThat(credit.killers()).isEmpty();
        assertThat(credit.killer()).isNull();
    }

    @Test
    @DisplayName("a pet nobody owns any more counts for nobody")
    void anAttackerNobodyAnswersFor() {
        FightDto mauling = fight().melee(WOLF, BOB).kill(WOLF, BOB).build();

        KillCredit.Credit credit = KillCredit.read(mauling, BOB, RULE, ownedBy(null)).orElseThrow();

        assertThat(credit.killers()).isEmpty();
        assertThat(credit.killer()).isNull();
    }

    @Test
    @DisplayName("a bystander in the same brawl gets no kill")
    void aBystanderGetsNoKill() {
        FightDto brawl = fight()
                .melee(DANA, EVE)
                .melee(EVE, DANA)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(KillCredit.read(brawl, BOB, RULE, THEMSELVES).orElseThrow().killers()).containsExactly(ALICE);
    }

    private static UnaryOperator<UUID> ownedBy(UUID owner) {
        return attacker -> WOLF.equals(attacker) ? owner : attacker;
    }
}
