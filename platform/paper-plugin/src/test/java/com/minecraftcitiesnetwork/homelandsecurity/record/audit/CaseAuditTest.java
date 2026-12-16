package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/** A stored case judged again: which wanted points are no longer held, and only where that is firm. */
class CaseAuditTest {

    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    /** The shipped rule, which counts stepping in for somebody else as defence. */
    private static final AttributionRule DEFENDING_OTHERS = RULE;

    /** The same window and share, from before stepping in for somebody else counted as defence. */
    private static final AttributionRule NOT_DEFENDING_OTHERS =
            new AttributionRule(RULE.windowMs(), RULE.fairShareFraction(), false);

    @Test
    void aCaseThatStillHoldsEveryoneChargedStands() {
        FightDto murder = Fights.fight().melee(Players.ALICE, Players.BOB).pause(2).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(CaseAudit.judge(murder, Players.BOB, Map.of(Players.ALICE, RULE), RULE)).isEmpty();
    }

    @Test
    @DisplayName("tapped, then a fall of their own: the rule names nobody, and the whole case goes")
    void aCaseThatNamesNobodyIsVoidedWhole() {
        FightDto fall = Fights.fight().meleeFor(Players.ALICE, Players.BOB, 1.0D).pause(2).fallKill(Players.BOB, 19.0D).build();

        Assertions.assertThat(CaseAudit.judge(fall, Players.BOB, Map.of(Players.ALICE, RULE), RULE)).hasValueSatisfying(finding -> {
            Assertions.assertThat(finding.action()).isEqualTo(CaseAudit.Action.VOID_CASE);
            Assertions.assertThat(finding.cleared()).containsExactly(Players.ALICE);
        });
    }

    @Test
    @DisplayName("a case that names nobody goes even with nobody charged: it can never be solved")
    void aCaseThatNamesNobodyGoesWithNobodyCharged() {
        FightDto fall = Fights.fight().meleeFor(Players.ALICE, Players.BOB, 1.0D).pause(2).fallKill(Players.BOB, 19.0D).build();

        Assertions.assertThat(CaseAudit.judge(fall, Players.BOB, Map.of(), RULE)).hasValueSatisfying(finding ->
                Assertions.assertThat(finding.action()).isEqualTo(CaseAudit.Action.VOID_CASE));
    }

    @Test
    @DisplayName("one of two charged did no share: their point goes, and the case and the killer's stay")
    void oneInnocentAmongTheGuiltyLosesOnlyTheirPoint() {
        FightDto murder = Fights.fight().meleeFor(Players.CARL, Players.BOB, 0.5D).pause(2).killFor(Players.ALICE, Players.BOB, 19.5D).build();

        Assertions.assertThat(CaseAudit.judge(murder, Players.BOB, Map.of(Players.ALICE, RULE, Players.CARL, RULE), RULE)).hasValueSatisfying(finding -> {
            Assertions.assertThat(finding.action()).isEqualTo(CaseAudit.Action.VOID_CHARGES);
            Assertions.assertThat(finding.cleared()).containsExactly(Players.CARL);
        });
    }

    @Test
    @DisplayName("charged for a killing in self-defence: the case stays, and the point goes")
    void aDefenderIsNotHeldToTheirPoint() {
        FightDto defence = Fights.fight().melee(Players.BOB, Players.ALICE).pause(2).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(CaseAudit.judge(defence, Players.BOB, Map.of(Players.ALICE, RULE), RULE)).hasValueSatisfying(finding -> {
            Assertions.assertThat(finding.action()).isEqualTo(CaseAudit.Action.VOID_CHARGES);
            Assertions.assertThat(finding.cleared()).containsExactly(Players.ALICE);
        });
    }

    @Test
    void aDefenderWhoWasNeverChargedLeavesTheCaseStanding() {
        FightDto defence = Fights.fight().melee(Players.BOB, Players.ALICE).pause(2).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(CaseAudit.judge(defence, Players.BOB, Map.of(), RULE)).isEmpty();
    }

    @Test
    @DisplayName("who struck first inside one second is not known, so nobody is cleared on it")
    void aVerdictThatTurnsOnTheOrderInsideASecondIsNotFirm() {
        // Both blows carry the same second. Read in this order ALICE was defending; read the other
        // way she opened. Stored before the order was kept, the case cannot say which.
        long sameSecond = 1_735_689_600_000L;
        FightDto exchange = Fights.fight()
                .meleeAt(sameSecond, Players.BOB, Players.ALICE)
                .meleeAt(sameSecond, Players.ALICE, Players.BOB)
                .killAt(sameSecond + 5_000L, Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(CaseAudit.judgeAsOrdered(exchange, Players.BOB, Map.of(Players.ALICE, RULE), RULE))
                .as("as loaded, it reads as defence")
                .isPresent();
        Assertions.assertThat(CaseAudit.judge(exchange, Players.BOB, Map.of(Players.ALICE, RULE), RULE))
                .as("and that is not enough to take a point off")
                .isEmpty();
    }

    @Test
    @DisplayName("a point is judged by the rule it was filed under, not the rule as it stands")
    void aPointIsJudgedByTheRuleItWasFiledUnder() {
        // BOB opens on CARL, ALICE is told she may step in, steps in and kills BOB.
        FightDto steppedIn = Fights.fight().melee(Players.BOB, Players.CARL).told(Players.BOB, Players.CARL, Players.ALICE).pause(2)
                .melee(Players.ALICE, Players.BOB).pause(2).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(CaseAudit.judge(steppedIn, Players.BOB, Map.of(Players.ALICE, NOT_DEFENDING_OTHERS), DEFENDING_OTHERS))
                .as("filed while stepping in was not defence: the point was right, and the setting changing since does not make it wrong")
                .isEmpty();
        Assertions.assertThat(CaseAudit.judge(steppedIn, Players.BOB, Map.of(Players.ALICE, DEFENDING_OTHERS), DEFENDING_OTHERS))
                .as("filed while it was: charging her was a mistake, whatever the setting is now")
                .hasValueSatisfying(finding -> Assertions.assertThat(finding.cleared()).containsExactly(Players.ALICE));
    }

    @Test
    @DisplayName("a blow in the second its striker died is of the life the recorder wrote it in: reordering that second changes nothing")
    void aBlowInTheSecondItsStrikerDiedIsOfItsStoredLife() {
        // Alice hits Bob in the very second Carl kills her. The blow says it is of her first life,
        // whichever way the rows of that second come back, and in that life she struck Bob first.
        long second = 1_735_689_600_000L;
        FightDto fight = Fights.fight()
                .meleeAt(second, Players.ALICE, Players.BOB)
                .killAt(second, Players.CARL, Players.ALICE)
                .meleeAt(second + 5_000L, Players.BOB, Players.ALICE)
                .killAt(second + 6_000L, Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE))
                .as("she opened on him in the life Carl ended")
                .isFalse();
        Assertions.assertThat(CaseAudit.judge(fight, Players.BOB, Map.of(Players.ALICE, RULE), RULE))
                .as("held however the second is read")
                .isEmpty();
    }

    @Test
    @DisplayName("a burn left behind by a defender who died: his point for her death is voided, however the seconds are read")
    void harmLeftBehindByADefenderIsFoundFirm() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(CaseAudit.judge(fight, Players.DANA, Map.of(Players.BOB, RULE), RULE)).hasValueSatisfying(finding ->
                Assertions.assertThat(finding.cleared()).containsExactly(Players.BOB));
    }

    @Test
    @DisplayName("stored before lives were kept: the killer's own death a second before his blow clears him as it always did")
    void aFightWithoutLivesIsAuditedAsBefore() {
        Fights shape = Fights.fight()
                .melee(Players.DANA, Players.EVE)
                .melee(Players.EVE, Players.DANA)
                .fallKill(Players.EVE, 1.0)
                .kill(Players.EVE, Players.DANA);

        Assertions.assertThat(CaseAudit.judge(shape.livesNotRecorded().build(), Players.DANA, Map.of(Players.EVE, RULE), RULE))
                .hasValueSatisfying(finding -> Assertions.assertThat(finding.cleared()).containsExactly(Players.EVE));
    }

    @Test
    @DisplayName("recorded with lives, the same killer is held to his point: in his new life he struck first")
    void theSameFightWithLivesHoldsThePoint() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.EVE)
                .melee(Players.EVE, Players.DANA)
                .fallKill(Players.EVE, 1.0)
                .kill(Players.EVE, Players.DANA)
                .build();

        Assertions.assertThat(CaseAudit.judge(fight, Players.DANA, Map.of(Players.EVE, RULE), RULE)).isEmpty();
    }
}
