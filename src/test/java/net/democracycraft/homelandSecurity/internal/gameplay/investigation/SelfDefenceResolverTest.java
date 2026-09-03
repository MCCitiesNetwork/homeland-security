package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Lives in the production package on purpose: {@code SelfDefenceResolver} is package-private.
 * <p>
 * Whether a killing counts as self-defence decides whether it is prosecuted at all. The old rule
 * read the first punch of the whole fight, so in a brawl that opened with two strangers trading
 * blows, two uninvolved people decided the verdict.
 */
class SelfDefenceResolverTest {

    /** The shipped rule, so these verdicts are the ones production reaches. */
    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    @Test
    void theDeceasedStruckTheirKillerFirst() {
        FightDto brawl = fight().melee(BOB, ALICE).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isTrue();
    }

    @Test
    void theKillerStruckFirst() {
        FightDto brawl = fight().melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("the first punch of the brawl belongs to two other people")
    void strangersOpeningTheBrawlDoNotDecideThisVerdict() {
        // The exact shape of the bug. CARL swings at DANA first, so under the old rule the verdict
        // for BOB's death was read off an exchange BOB was not part of.
        FightDto brawl = fight()
                .melee(CARL, DANA)
                .melee(DANA, CARL)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE))
                .as("ALICE struck BOB first, so this is not self-defence, whatever CARL and DANA did")
                .isFalse();
    }

    @Test
    @DisplayName("an earlier death of the same player closes the window")
    void anEarlierDeathClosesTheWindow() {
        // BOB dies twice in one fight. The exchange before the first death cannot decide the second.
        FightDto brawl = fight()
                .melee(BOB, ALICE)
                .kill(ALICE, BOB)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE))
                .as("the second killing is judged on its own exchange, in which ALICE struck first")
                .isFalse();
    }

    @Test
    void killedByAMobIsNotSelfDefence() {
        FightDto brawl = fight().melee(BOB, ALICE).mobKill(BOB, "ZOMBIE").build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    void noLethalHitOnTheDeceased() {
        FightDto brawl = fight().melee(BOB, ALICE).melee(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    void missesInsideTheWindowAreIgnored() {
        // BOB's arrow never landed, so it is not a first strike.
        FightDto brawl = fight().miss(BOB, ALICE).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    void strikingAThirdPartyFirstIsNotSelfDefenceAgainstTheKiller() {
        FightDto brawl = fight().melee(BOB, CARL).melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    void theKillingBlowItselfIsInsideTheWindow() {
        // BOB's only strike on ALICE is simultaneous with nothing else: the whole window is the
        // killing blow, and BOB struck nobody, so there is no defence to find.
        FightDto brawl = fight().kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("a lethal hit that did not land is not a killing blow")
    void aLethalHitThatMissedIsNotAKillingBlow() {
        // A record flagged lethal that never landed is contradictory data, not a killing, so there
        // is nothing to judge. Both this and DeathCause now read the killing blow through
        // LethalAttacks; they used to disagree about whether a miss could be one.
        FightDto brawl = fight().melee(BOB, ALICE).lethalMiss(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    void theWholeFightBeingSomebodyElseIsNotSelfDefence() {
        FightDto brawl = fight().melee(CARL, DANA).kill(CARL, DANA).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }
}
