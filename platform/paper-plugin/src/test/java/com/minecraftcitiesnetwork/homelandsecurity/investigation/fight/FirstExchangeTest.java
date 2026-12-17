package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/**
 * When two players have first come to blows. It is between whoever answers on each side, so an owner
 * and their wolf open one exchange, and lit TNT opens its lighter's.
 */
class FirstExchangeTest {

    private static final UUID REX = UUID.fromString("0d09f00d-0000-4000-8000-00000000d09f");
    private static final LocationDto HERE = LocationDto.of(Players.OVERWORLD, 10.0D, 64.0D, 10.0D);

    private final FightManagerImp fights = new FightManagerImp();
    private final List<String> heard = new ArrayList<>();
    private final FirstExchangeObserver observer =
            (opening, _) -> heard.add(name(opening.answeringAttacker().orElseThrow()) + ">" + name(opening.answeringVictim()));

    @Test
    @DisplayName("a wolf's bite after its owner's punch opens nothing new")
    void anOwnerAndTheirPetAreOneSide() {
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        route(hit(REX, Players.BOB), Players.ALICE, Players.BOB);

        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("a wolf's bite opens the exchange for its owner")
    void aPetsBiteOpensItsOwnersExchange() {
        route(hit(REX, Players.BOB), Players.ALICE, Players.BOB);

        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("a hit on somebody's wolf opens the exchange with its owner")
    void aHitOnAPetOpensTheExchangeWithItsOwner() {
        route(hit(Players.BOB, REX), Players.BOB, Players.ALICE);
        route(hit(Players.BOB, Players.ALICE), Players.BOB, Players.ALICE);

        Assertions.assertThat(heard).containsExactly("BOB>ALICE");
    }

    @Test
    @DisplayName("TNT somebody lit opens the exchange for its lighter, once")
    void aBlastOpensItsLightersExchange() {
        route(blast(Players.BOB), Players.ALICE, Players.BOB);
        route(blast(Players.BOB), Players.ALICE, Players.BOB);

        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("TNT nobody lit opens nothing")
    void aBlastNobodyLitOpensNothing() {
        routeByNobody(blast(Players.BOB), Players.BOB);

        Assertions.assertThat(heard).isEmpty();
    }

    @Test
    @DisplayName("the blows of a duel are no exchange: the first blow after it is told as a first blow")
    void aLawfulHitStartsNoExchange() {
        AttackDto duelling = hit(Players.ALICE, Players.BOB);
        ((RecordedAttack) duelling).answers(Players.ALICE, Players.BOB, Lawfulness.DUEL);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, duelling, observer, _ -> 0);
        heard.clear();

        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);

        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("who somebody has an exchange going with is whoever answers on the other side, and not a duellist they only hit lawfully")
    void exchangedWithNamesTheOtherSides() {
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        AttackDto duelling = hit(Players.ALICE, Players.CARL);
        ((RecordedAttack) duelling).answers(Players.ALICE, Players.CARL, Lawfulness.DUEL);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, duelling, observer, _ -> 0);

        FightDtoImp open = FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.ALICE).orElseThrow();

        Assertions.assertThat(open.exchangedWith(Players.ALICE)).containsExactly(Players.BOB);
        Assertions.assertThat(open.exchangedWith(Players.BOB)).containsExactly(Players.ALICE);
        Assertions.assertThat(open.exchangedWith(Players.CARL)).isEmpty();
    }

    @Test
    @DisplayName("a death in a brawl leaves the others in their fight, with who struck first still known")
    void aDeathLeavesTheOthersInTheirFight() {
        route(hit(Players.ALICE, Players.CARL), Players.ALICE, Players.CARL);
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        heard.clear();

        FightDto closed = FightRouting.closeOrCreateFallbackFight(fights, () -> FightLimits.DEFAULT, Players.BOB);
        FightRouting.carryOn(fights, closed, Players.BOB, AttributionRule.DEFAULT);

        Assertions.assertThat(closed.attacks()).as("the case keeps the whole fight").hasSize(2);
        Optional<FightDtoImp> goingOn = FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.CARL);
        Assertions.assertThat(goingOn).as("Carl is still in a fight with Alice").isPresent();
        Assertions.assertThat(goingOn.orElseThrow().attacks()).hasSize(2);
        Assertions.assertThat(goingOn.orElseThrow().attacks()).extracting(AttackDto::uniqueIdentifier)
                .as("a hit is stored once, under one case: each copy has an id of its own")
                .doesNotContainAnyElementsOf(closed.attacks().stream().map(AttackDto::uniqueIdentifier).toList());

        // Carl hitting back is no first blow: Alice opened on him before Bob died.
        route(hit(Players.CARL, Players.ALICE), Players.CARL, Players.ALICE);
        Assertions.assertThat(heard).isEmpty();
        // Bob starts afresh with everybody: Alice hitting him again is told as a first blow.
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("what the dead had done to somebody else is still in that somebody's fight")
    void theDeadPlayersHitsOnOthersCarryOn() {
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        AttackDto ownFall = EntityAttackDto.of(TimestampDto.now(), Players.ALICE, HERE, true, 20.0D, true, "FALL");
        routeByNobody(ownFall, Players.ALICE);

        FightDto closed = FightRouting.closeOrCreateFallbackFight(fights, () -> FightLimits.DEFAULT, Players.ALICE);
        FightRouting.carryOn(fights, closed, Players.ALICE, AttributionRule.DEFAULT);

        Optional<FightDtoImp> bobs = FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.BOB);
        Assertions.assertThat(bobs).as("Bob was beaten by Alice, and her dying does not undo it").isPresent();
        Assertions.assertThat(bobs.orElseThrow().attacks()).anySatisfy(attack -> {
            Assertions.assertThat(attack.victimUniqueIdentifier()).isEqualTo(Players.BOB);
            Assertions.assertThat(attack.answeringAttacker()).contains(Players.ALICE);
        });
    }

    @Test
    @DisplayName("a death in a fight where nobody else was hit leaves no fight behind")
    void aDeathBetweenTwoLeavesNothing() {
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);

        FightDto closed = FightRouting.closeOrCreateFallbackFight(fights, () -> FightLimits.DEFAULT, Players.BOB);
        FightRouting.carryOn(fights, closed, Players.BOB, AttributionRule.DEFAULT);

        Assertions.assertThat(FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.ALICE)).isEmpty();
    }

    @Test
    @DisplayName("somebody who died earlier in a fight still starts afresh after somebody else dies in it")
    void anEarlierDeathStaysForgottenAtTheNextDeath() {
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        route(hit(Players.ALICE, Players.CARL), Players.ALICE, Players.CARL);
        route(killing(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        FightRouting.carryOn(fights, FightRouting.closeOrCreateFallbackFight(fights, () -> FightLimits.DEFAULT, Players.BOB),
                Players.BOB, AttributionRule.DEFAULT);
        route(killing(Players.ALICE, Players.CARL), Players.ALICE, Players.CARL);
        FightRouting.carryOn(fights, FightRouting.closeOrCreateFallbackFight(fights, () -> FightLimits.DEFAULT, Players.CARL),
                Players.CARL, AttributionRule.DEFAULT);
        Assertions.assertThat(FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.ALICE))
                .as("Alice's blows on Bob keep the fight going").isPresent();
        heard.clear();

        // Carried on a second time, the fight must not take Alice's blows on Bob's earlier life for
        // an exchange still going.
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("somebody killed where it opens no case starts afresh too: the next blow on them is a first blow")
    void aDeathThatOpensNoCaseForgetsTheExchange() {
        route(hit(Players.ALICE, Players.CARL), Players.ALICE, Players.CARL);
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        FightDtoImp open = FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.BOB).orElseThrow();
        open.addStepInNotice(new StepInNotice(Players.ALICE, Players.BOB, Players.CARL, 1_735_689_600_000L));
        open.addStepInNotice(new StepInNotice(Players.ALICE, Players.CARL, Players.BOB, 1_735_689_601_000L));
        // Bob dies of a fall of his own: nobody answers for it, and it opens no case.
        AttackDto ownFall = EntityAttackDto.of(TimestampDto.now(), Players.BOB, HERE, true, 20.0D, false, "FALL");
        routeByNobody(ownFall, Players.BOB);
        heard.clear();

        FightRouting.afterDeathThatOpensNoCase(fights, () -> FightLimits.DEFAULT, Players.BOB, AttributionRule.DEFAULT, TimestampDto.now());

        Assertions.assertThat(ownFall.wasLethal()).as("the fall is stamped as what killed him").isTrue();
        FightDtoImp goingOn = FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.ALICE).orElseThrow();
        Assertions.assertThat(goingOn.fightUniqueIdentifier()).as("the same fight goes on").isEqualTo(open.fightUniqueIdentifier());
        Assertions.assertThat(goingOn.stepInNotices())
                .as("the notice telling Bob he may step in goes with him; the one telling Carl he may defend Bob stays")
                .extracting(StepInNotice::bystander).containsExactly(Players.CARL);
        route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
        // Nobody else's exchange is forgotten.
        route(hit(Players.CARL, Players.ALICE), Players.CARL, Players.ALICE);
        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("a fight whose deaths open no case does not grow by its whole history")
    void deathsThatOpenNoCaseDoNotGrowTheFight() {
        int afterTwo = 0;
        for (int round = 0; round < 20; round++) {
            route(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB);
            FightRouting.afterDeathThatOpensNoCase(fights, () -> FightLimits.DEFAULT, Players.BOB, AttributionRule.DEFAULT, TimestampDto.now());
            route(hit(Players.BOB, Players.ALICE), Players.BOB, Players.ALICE);
            FightRouting.afterDeathThatOpensNoCase(fights, () -> FightLimits.DEFAULT, Players.ALICE, AttributionRule.DEFAULT, TimestampDto.now());
            if (round == 1) {
                afterTwo = openFightOf(Players.ALICE).attacks().size();
            }
        }

        Assertions.assertThat(fights.fights()).as("one fight, going on").hasSize(1);
        Assertions.assertThat(openFightOf(Players.ALICE).attacks()).hasSize(afterTwo).hasSizeLessThan(4);
    }

    private FightDtoImp openFightOf(UUID player) {
        return FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, player).orElseThrow();
    }

    @Test
    @DisplayName("harm left behind by somebody who died tells nobody, and their first blow after is still a first blow")
    void harmLeftBehindStartsNoExchange() {
        routeIn(killing(Players.CARL, Players.ALICE), Players.CARL, Players.ALICE, 0, 0);
        heard.clear();
        // Her burn, lit in the life Carl ended.
        routeIn(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB, 0, 0);

        Assertions.assertThat(heard).as("nobody is told of a fight its answerer is not in").isEmpty();
        routeIn(hit(Players.ALICE, Players.BOB), Players.ALICE, Players.BOB, 1, 0);
        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("a wolf struck while its owner is dead tells nobody; struck again once she is back, its fight goes on and tells nobody")
    void aPetStruckWhileItsOwnerIsDeadStartsNoExchange() {
        routeIn(killing(Players.CARL, Players.ALICE), Players.CARL, Players.ALICE, 0, 0);
        heard.clear();
        // Her wolf, struck while she is dead: on the life Carl ended.
        routeIn(at(0L, Players.BOB, REX), Players.BOB, Players.ALICE, 0, 0);

        Assertions.assertThat(heard).as("nobody is told of a fight with a life that has ended").isEmpty();
        routeIn(at(2_000L, Players.BOB, REX), Players.BOB, Players.ALICE, 0, 1);
        Assertions.assertThat(heard).as("the wolf's fight carried on into the life she came back to").isEmpty();
    }

    @Test
    @DisplayName("struck again once she is back, after a lull longer than the window, her wolf's fight is a new one: a first blow")
    void aPetStruckAfterALullOnceItsOwnerIsBackIsAFirstBlow() {
        routeIn(killing(Players.CARL, Players.ALICE), Players.CARL, Players.ALICE, 0, 0);
        heard.clear();
        routeIn(at(0L, Players.BOB, REX), Players.BOB, Players.ALICE, 0, 0);
        routeIn(at(FightLimits.DEFAULT.exchangeLullMillis() + 1_000L, Players.BOB, REX), Players.BOB, Players.ALICE, 0, 1);

        Assertions.assertThat(heard).containsExactly("BOB>ALICE");
    }

    @Test
    @DisplayName("a lawful bite carries no wolf's fight on: its owner's first blow once back is a first blow")
    void aLawfulBiteCarriesNothingOn() {
        routeIn(killing(Players.CARL, Players.ALICE), Players.CARL, Players.ALICE, 0, 0);
        heard.clear();
        // Her wolf bites Bob while she is dead, inside a duel of theirs.
        AttackDto bite = at(0L, REX, Players.BOB);
        ((RecordedAttack) bite).answers(Players.ALICE, Players.BOB, Lawfulness.DUEL);
        ((RecordedAttack) bite).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, bite, observer, _ -> 0);
        routeIn(at(2_000L, Players.ALICE, Players.BOB), Players.ALICE, Players.BOB, 1, 0);

        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    @Test
    @DisplayName("a wolf's fight with somebody who has died since carries nothing on: its owner's first blow on them once back is a first blow")
    void aPetsFightWithSomebodyDeadSinceCarriesNothingOn() {
        routeIn(killing(Players.CARL, Players.ALICE), Players.CARL, Players.ALICE, 0, 0);
        routeIn(at(0L, Players.BOB, REX), Players.BOB, Players.ALICE, 0, 0);
        routeIn(killing(Players.CARL, Players.BOB), Players.CARL, Players.BOB, 0, 0);
        heard.clear();
        routeIn(at(2_000L, Players.ALICE, Players.BOB), Players.ALICE, Players.BOB, 1, 1);

        Assertions.assertThat(heard).containsExactly("ALICE>BOB");
    }

    /** A blow this many milliseconds after the first of these. */
    private static AttackDto at(long afterMs, UUID attacker, UUID victim) {
        return WeaponAttackDto.of(TimestampDto.of(1_735_689_600_000L + afterMs), attacker, victim, HERE, true, 4.0D, false, new byte[0]);
    }

    @Test
    @DisplayName("a fall Alice's arrow sent Bob on after she died tells nobody: it is of the life Bob ended")
    void aFallAfterARangedKnockByTheDeadTellsNobody() {
        routeIn(killing(Players.BOB, Players.ALICE), Players.BOB, Players.ALICE, 0, 0);
        heard.clear();
        routeIn(HazardAttackDto.of(TimestampDto.now(), Players.ALICE, Players.BOB, HERE, 18.0D, false, Hazard.FALL, new byte[0]),
                Players.ALICE, Players.BOB, 0, 0);

        Assertions.assertThat(heard).isEmpty();
    }

    private void routeIn(AttackDto attack, UUID answeringAttacker, UUID answeringVictim, int attackerLife, int victimSideLife) {
        ((RecordedAttack) attack).answers(answeringAttacker, answeringVictim, Lawfulness.CRIME);
        ((RecordedAttack) attack).inLives(attackerLife, victimSideLife);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, attack, observer, _ -> 0);
    }

    private void route(AttackDto attack, UUID answeringAttacker, UUID answeringVictim) {
        ((RecordedAttack) attack).answers(answeringAttacker, answeringVictim, Lawfulness.CRIME);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, attack, observer, _ -> 0);
    }

    private void routeByNobody(AttackDto attack, UUID answeringVictim) {
        ((RecordedAttack) attack).answeredByNobody(answeringVictim, Lawfulness.CRIME);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, attack, observer, _ -> 0);
    }

    private static AttackDto hit(UUID attacker, UUID victim) {
        return WeaponAttackDto.of(TimestampDto.now(), attacker, victim, HERE, true, 4.0D, false, new byte[0]);
    }

    private static AttackDto killing(UUID attacker, UUID victim) {
        return WeaponAttackDto.of(TimestampDto.now(), attacker, victim, HERE, true, 20.0D, true, new byte[0]);
    }

    private static AttackDto blast(UUID victim) {
        return EntityAttackDto.of(TimestampDto.now(), victim, HERE, true, 6.0D, false, "TNT");
    }

    private static String name(UUID id) {
        return Players.ALICE.equals(id) ? "ALICE" : Players.BOB.equals(id) ? "BOB" : "REX";
    }
}
