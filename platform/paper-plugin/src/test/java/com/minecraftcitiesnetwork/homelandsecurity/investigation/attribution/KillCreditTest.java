package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

/**
 * Who a kill counts for. It has to be who the case names, or the kill limit and the case tell two
 * stories about one death.
 */
class KillCreditTest {

    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    /** A wolf, and the player it belongs to. */
    private static final UUID WOLF = UUID.nameUUIDFromBytes(new byte[] {'w', 'o', 'l', 'f'});

    @Test
    @DisplayName("killed by the Thorns of somebody they attacked: nobody's kill, so the limit counts nothing for the wearer")
    void thornsIsNobodysKill() {
        Fights recorded = Fights.fight()
                .consentHitFor(Players.ALICE, Players.BOB, 2.0D)
                .thornsFor(Players.BOB, Players.ALICE, 2.0D)
                .thornsFor(Players.BOB, Players.ALICE, 2.0D);
        TimestampDto diedAt = TimestampDto.of(recorded.nextTimestampMs());
        FightDto fight = recorded.build();
        KillingBlows.stamp(fight, Players.ALICE, RULE, diedAt);

        KillCredit.Credit credit = KillCredit.read(fight, Players.ALICE, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).isEmpty();
        Assertions.assertThat(credit.killer()).isEmpty();
    }

    @Test
    void oneKillerIsOneKill() {
        FightDto brawl = Fights.fight().melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        KillCredit.Credit credit = KillCredit.read(brawl, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).containsExactly(Players.ALICE);
        Assertions.assertThat(credit.killer()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("two who each did their share both get the kill; the killing blow names the killer")
    void everyoneTheCaseNamesGetsTheKill() {
        // ALICE did forty percent and CARL sixty, and ALICE landed the last hit. The case names
        // both. Counting the kill for one of them let the other kill BOB again for nothing.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 12.0)
                .meleeFor(Players.ALICE, Players.BOB, 4.0)
                .killFor(Players.ALICE, Players.BOB, 4.0)
                .build();

        KillCredit.Credit credit = KillCredit.read(brawl, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).containsExactlyInAnyOrder(Players.ALICE, Players.CARL);
        Assertions.assertThat(credit.killer()).as("whoever landed the blow, not whoever did the most").contains(Players.ALICE);
        Assertions.assertThat(credit.killers())
                .as("exactly who the case names")
                .containsExactlyInAnyOrderElementsOf(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE));
    }

    @Test
    @DisplayName("a tap that was no share of the killing is no kill")
    void aTapIsNotAKill() {
        FightDto brawl = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 1.0)
                .meleeFor(Players.ALICE, Players.BOB, 10.0)
                .killFor(Players.ALICE, Players.BOB, 9.0)
                .build();

        Assertions.assertThat(KillCredit.read(brawl, Players.BOB, RULE).orElseThrow().killers()).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("launched to their death: the kill is the launcher's, not whoever tapped them in the air")
    void theLauncherGetsTheKill() {
        FightDto launch = Fights.fight()
                .pull(Players.ALICE, Players.BOB)
                .meleeFor(Players.CARL, Players.BOB, 1.0)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0)
                .build();

        KillCredit.Credit credit = KillCredit.read(launch, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).containsExactly(Players.ALICE);
        Assertions.assertThat(credit.killer()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("punched, then a fall nobody sent them on: nobody's kill")
    void aFallNobodyCausedIsNobodysKill() {
        // The server's own killer is whoever hurt them in the last five seconds, so this was
        // ALICE's kill and nobody's murder.
        Fights recorded = Fights.fight().melee(Players.ALICE, Players.BOB).fall(Players.BOB, 18.0);
        TimestampDto diedAt = TimestampDto.of(recorded.nextTimestampMs());
        FightDto brawl = recorded.build();
        KillingBlows.stamp(brawl, Players.BOB, RULE, diedAt);

        Optional<KillCredit.Credit> credit = KillCredit.read(brawl, Players.BOB, RULE);

        Assertions.assertThat(credit).as("the record does say: nobody").isPresent();
        Assertions.assertThat(credit.get().killers()).isEmpty();
        Assertions.assertThat(credit.get().killer()).isEmpty();
    }

    @Test
    @DisplayName("killed by a creature after a tap: the record says nobody, and the server's killer does not stand in")
    void aCreaturesKillIsNobodys() {
        // The server credits whoever hurt them in the last five seconds, so this was once ALICE's
        // kill and nobody's murder: the kill limit and the case told different stories.
        FightDto mauled = Fights.fight().meleeFor(Players.ALICE, Players.BOB, 1.0D).mobKill(Players.BOB, "ZOMBIE").build();

        KillCredit.Credit credit = KillCredit.read(mauled, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).isEmpty();
        Assertions.assertThat(credit.killer()).isEmpty();
    }

    @Test
    @DisplayName("killed by TNT somebody lit: the kill is the lighter's, as the case is")
    void aBlastIsItsLightersKill() {
        FightDto blast = Fights.fight().blastFor(Players.ALICE, Players.BOB, 8.0D).blastKillFor(Players.ALICE, Players.BOB, 12.0D).build();

        KillCredit.Credit credit = KillCredit.read(blast, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).containsExactly(Players.ALICE);
        Assertions.assertThat(credit.killer()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("killed inside a duel: nobody's kill, though the hits are on record")
    void aLawfulKillingCountsForNobody() {
        FightDto duel = Fights.fight().lawfulHitFor(Players.ALICE, Players.BOB, 10.0D).lawfulKillFor(Players.ALICE, Players.BOB, 10.0D).build();

        KillCredit.Credit credit = KillCredit.read(duel, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).isEmpty();
        Assertions.assertThat(credit.killer()).isEmpty();
    }

    @Test
    @DisplayName("beaten to the last heart and finished by a zombie: the kill is the player's, with no killer to name")
    void aCreaturesLastBlowLeavesTheKillWithWhoDidTheDamage() {
        FightDto brawl = Fights.fight().meleeFor(Players.ALICE, Players.BOB, 19.0D).mobKillFor(Players.BOB, "ZOMBIE", 1.0D).build();

        Optional<KillCredit.Credit> credit = KillCredit.read(brawl, Players.BOB, RULE);

        Assertions.assertThat(credit).isPresent();
        Assertions.assertThat(credit.get().killers()).containsExactly(Players.ALICE);
        Assertions.assertThat(credit.get().killer()).as("the zombie dealt the blow").isEmpty();
    }

    @Test
    void aDeathTheFightDoesNotExplainIsLeftToTheServer() {
        Assertions.assertThat(KillCredit.read(Fights.fight().melee(Players.ALICE, Players.BOB).build(), Players.BOB, RULE)).isEmpty();
        Assertions.assertThat(KillCredit.read(Fights.fight().build(), Players.BOB, RULE)).isEmpty();
    }

    @Test
    @DisplayName("a pet's kill is its owner's, once")
    void aPetsKillIsItsOwners() {
        FightDto mauling = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 6.0)
                .petBite(WOLF, Players.ALICE, Players.BOB, 6.0)
                .petKill(WOLF, Players.ALICE, Players.BOB, 6.0)
                .build();

        KillCredit.Credit credit = KillCredit.read(mauling, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).as("ALICE and her wolf are one player").containsExactly(Players.ALICE);
        Assertions.assertThat(credit.killer()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("an owner killed by their own pet did not kill themselves")
    void anOwnerKilledByTheirOwnPet() {
        // Production writes such a bite nowhere; a case stored with one must still read this way.
        FightDto mauling = Fights.fight().petBite(WOLF, Players.BOB, Players.BOB, 6.0).petKill(WOLF, Players.BOB, Players.BOB, 6.0).build();

        KillCredit.Credit credit = KillCredit.read(mauling, Players.BOB, RULE).orElseThrow();

        Assertions.assertThat(credit.killers()).isEmpty();
        Assertions.assertThat(credit.killer()).isEmpty();
    }

    @Test
    @DisplayName("a bystander in the same brawl gets no kill")
    void aBystanderGetsNoKill() {
        FightDto brawl = Fights.fight()
                .melee(Players.DANA, Players.EVE)
                .melee(Players.EVE, Players.DANA)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(KillCredit.read(brawl, Players.BOB, RULE).orElseThrow().killers()).containsExactly(Players.ALICE);
    }
}
