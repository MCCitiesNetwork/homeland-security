package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillCredit;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A fight goes on after a death in it, without the hits nobody can read any more. What it leaves
 * out must change no verdict for the lives still in play: each question asked of the carried fight
 * is asked of the same fight carried whole, and the answers must agree.
 */
class CarriedFightTest {

    /** Defending others on, so the step-in half of self-defence is asked as well. */
    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    private static final UUID REX = UUID.nameUUIDFromBytes("rex".getBytes(StandardCharsets.UTF_8));
    private static final List<UUID> PLAYERS = List.of(Players.ALICE, Players.BOB, Players.CARL, Players.DANA, Players.EVE);
    private static final byte[] SWORD = {21, 22, 23};
    private static final LocationDto HERE = LocationDto.of(Players.OVERWORLD, 3.5D, 64.0D, -7.25D);

    /** Seconds further apart than the fight keeps what a life that ended can still be written about. */
    private static final long PAST_THE_HORIZON_SECONDS = FightPrune.KEPT_AFTER_A_LIFE.toSeconds() + 60L;

    /**
     * Five players and four deaths. Some hits are on somebody who died since, by somebody who has
     * not; some have nobody on either end still in the life they were dealt in.
     */

    private static List<AttackDto> brawl() {
        return List.copyOf(Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.CARL, Players.DANA)
                .mobHit(Players.EVE, "ZOMBIE")
                .melee(Players.EVE, Players.CARL)
                .melee(Players.DANA, Players.EVE)
                .kill(Players.CARL, Players.EVE)
                .melee(Players.EVE, Players.ALICE)
                .melee(Players.ALICE, Players.CARL)
                .kill(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.ALICE)
                .melee(Players.CARL, Players.BOB)
                .kill(Players.BOB, Players.CARL)
                .build().attacks());
    }

    /**
     * The same brawl, and then, long enough after that nothing more can be written about the lives
     * that ended in it, a zombie kills Eve: the death that carries the fight on, and prunes it.
     */
    private static List<AttackDto> brawlPastTheHorizon() {
        List<AttackDto> hits = new ArrayList<>(brawl());
        long after = lastAt(hits) + PAST_THE_HORIZON_SECONDS * 1_000L;
        AttackDto zombie = EntityAttackDto.of(TimestampDto.of(after), Players.EVE, HERE, true, 20.0D, true, "ZOMBIE");
        ((RecordedAttack) zombie).answeredByNobody(Players.EVE, Lawfulness.CRIME);
        ((RecordedAttack) zombie).inLives(0, 1);
        hits.add(zombie);
        return List.copyOf(hits);
    }

    @Test
    @DisplayName("a carried fight leaves out only what no rule reads: every verdict for the living agrees with the whole fight")
    void whatIsLeftOutChangesNoVerdict() {
        List<AttackDto> hits = brawl();
        FightDtoImp carried = played(hits);
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));
        everybodyTold(carried);
        everybodyTold(whole);

        Assertions.assertThat(carried.attacks()).as("something was left out").hasSizeLessThan(whole.attacks().size());
        List<String> fromCarried = verdicts(carried, lastAt(hits));
        List<String> fromWhole = verdicts(whole, lastAt(hits));
        Assertions.assertThat(fromCarried).containsExactlyElementsOf(fromWhole);
        Assertions.assertThat(fromWhole)
                .as("the questions reach back into the history, so they could disagree")
                .anyMatch(line -> line.startsWith("defending") && line.endsWith("true"))
                .anyMatch(line -> line.startsWith("named") && line.contains(","))
                .anyMatch(line -> line.startsWith("in combat") && line.endsWith("true"));
    }

    @Test
    @DisplayName("notices told before the deaths, all within the horizon: kept, and every verdict agrees with them all")
    void noticesToldBeforeTheDeathsChangeNoVerdict() {
        // Two deaths, and three who live through them.
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.CARL, Players.DANA)
                .melee(Players.EVE, Players.CARL)
                .melee(Players.BOB, Players.EVE)
                .kill(Players.ALICE, Players.DANA)
                .melee(Players.CARL, Players.ALICE)
                .melee(Players.BOB, Players.CARL)
                .kill(Players.EVE, Players.BOB)
                .melee(Players.ALICE, Players.EVE)
                .build().attacks());
        FightDtoImp carried = played(hits, CarriedFightTest::everybodyTold);

        // A notice tells of one life of each of the three. Within the horizon one whose attacker has
        // died since is kept, since their pet's fight may still carry that life on into the next; one
        // whose bystander has died since still proves what they did in the life it told them in.
        Set<UUID> died = hits.stream().filter(AttackDto::wasLethal).map(AttackDto::victimUniqueIdentifier).collect(Collectors.toSet());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));
        everybodyTold(whole);
        Assertions.assertThat(carried.stepInNotices()).as("some about an attacker who has died since, within the horizon")
                .anyMatch(notice -> died.contains(notice.attacker()));
        Assertions.assertThat(carried.stepInNotices()).as("some told a bystander who has died since").anyMatch(notice -> died.contains(notice.bystander()));
        Assertions.assertThat(carried.stepInNotices()).as("some name a defended player who died").anyMatch(notice -> died.contains(notice.victim()));
        Assertions.assertThat(whole.stepInNotices()).containsAll(carried.stepInNotices());

        List<String> fromCarried = verdicts(carried, lastAt(hits));
        List<String> fromWhole = verdicts(whole, lastAt(hits));
        Assertions.assertThat(fromWhole).as("somebody is cleared for stepping in, so the notices decide something")
                .anyMatch(line -> line.startsWith("defending") && line.endsWith("true"));
        Assertions.assertThat(IntStream.range(0, fromWhole.size()).filter(line -> !fromWhole.get(line).equals(fromCarried.get(line)))
                .mapToObj(line -> fromCarried.get(line) + " | whole: " + fromWhole.get(line)).toList()).isEmpty();
    }

    @Test
    @DisplayName("a defender who stepped in while the defended lived is still cleared when the attacker dies after them")
    void aNoticeOutlivesTheDefended() {
        // Bob attacks Carl, and Alice is told. She steps in, Bob kills Carl, the fight goes on, and Alice kills Bob.
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build().attacks());
        // The fight Bob's case takes: carried on after Carl's death, with the blow that killed Bob.
        FightDtoImp atBobsDeath = played(hits.subList(0, 4), fight -> fight.addStepInNotice(toldAtTheStart(Players.BOB, Players.CARL, Players.ALICE)));
        atBobsDeath.addAttack(hits.get(4));

        Assertions.assertThat(atBobsDeath.stepInNotices()).as("Carl's death does not take Alice's notice").hasSize(1);
        Assertions.assertThat(SelfDefenceResolver.wasDefending(atBobsDeath, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("harm left behind by the dead changes nothing a carried fight says: every verdict agrees with the whole fight")
    void harmLeftBehindChangesNoVerdict() {
        // Dana opens on Bob, who sets her alight; Carl and Eve fight beside them. Dana kills Bob, and
        // his fire burns on in her while the others go on.
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .melee(Players.CARL, Players.EVE)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.EVE, Players.CARL)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.ALICE, Players.EVE)
                .build().attacks());
        FightDtoImp carried = played(hits);
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));
        everybodyTold(carried);
        everybodyTold(whole);

        List<String> fromCarried = verdicts(carried, lastAt(hits));
        List<String> fromWhole = verdicts(whole, lastAt(hits));
        Assertions.assertThat(IntStream.range(0, fromWhole.size()).filter(line -> !fromWhole.get(line).equals(fromCarried.get(line)))
                .mapToObj(line -> fromCarried.get(line) + " | whole: " + fromWhole.get(line)).toList()).isEmpty();
        Assertions.assertThat(carried.attacks()).as("the burn ticks are carried, and still of the life that ended")
                .filteredOn(attack -> attack instanceof HazardAttackDto && attack.answeringAttacker().equals(Optional.of(Players.BOB)))
                .as("all lit in the life Dana ended").hasSize(3).allMatch(attack -> attack.attackerLife().orElse(-1) == 0);
    }

    @Test
    @DisplayName("a wolf struck while its owner is dead changes nothing a carried fight says: every verdict agrees with the whole fight")
    void aPetStruckWhileItsOwnerIsDeadChangesNoVerdict() {
        // Dana opens on Bob and his wolf bites her; Carl and Eve fight beside them. Dana kills Bob,
        // strikes the wolf while he is dead, and the wolf fights on for him until he is back.
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0)
                .melee(Players.CARL, Players.EVE)
                .kill(Players.DANA, Players.BOB)
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .melee(Players.EVE, Players.CARL)
                .melee(Players.BOB, Players.DANA)
                .melee(Players.ALICE, Players.EVE)
                .build().attacks());
        FightDtoImp carried = played(hits);
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));
        everybodyTold(carried);
        everybodyTold(whole);

        List<String> fromCarried = verdicts(carried, lastAt(hits));
        List<String> fromWhole = verdicts(whole, lastAt(hits));
        Assertions.assertThat(IntStream.range(0, fromWhole.size()).filter(line -> !fromWhole.get(line).equals(fromCarried.get(line)))
                .mapToObj(line -> fromCarried.get(line) + " | whole: " + fromWhole.get(line)).toList()).isEmpty();
        Assertions.assertThat(carried.attacks()).as("the blow on the wolf is carried, and still on the life that ended")
                .filteredOn(attack -> attack.victimUniqueIdentifier().equals(REX))
                .singleElement().satisfies(attack -> Assertions.assertThat(attack.victimSideLife()).hasValue(0));
    }

    @Test
    @DisplayName("a wolf struck while its owner is dead is kept and let go as its bites are: while anybody on it is still in that life")
    void aPetStruckWhileItsOwnerIsDeadIsLetGoAsItsBitesAre() {
        // Carl and Eve fight beside them, so the fight goes on after each death.
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.CARL, Players.EVE)
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .melee(Players.BOB, Players.DANA)
                .kill(Players.BOB, Players.DANA)
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .petKilled(Players.CARL, REX, Players.BOB)
                .melee(Players.CARL, Players.EVE)
                .pause(PAST_THE_HORIZON_SECONDS)
                .kill(Players.CARL, Players.EVE)
                .build().attacks());
        FightDtoImp whileTheWolfLives = played(hits.subList(0, 9));
        FightDtoImp onceItIsDead = played(hits);
        // Dana's blow on the wolf while Bob was dead, and the wolf's bite on her then.
        Predicate<AttackDto> struckBehind = attack -> attack.victimUniqueIdentifier().equals(REX) && !attack.wasLethal();
        Predicate<AttackDto> leftBehind = attack -> attack instanceof AttackerAttackDto dealt && dealt.attackerUniqueIdentifier().equals(REX);

        Assertions.assertThat(whileTheWolfLives.attacks()).as("Bob and Dana have died since, the wolf has not")
                .filteredOn(struckBehind).hasSize(1);
        Assertions.assertThat(whileTheWolfLives.attacks()).filteredOn(leftBehind).hasSize(1);
        Assertions.assertThat(onceItIsDead.attacks()).as("everybody on them has died since").noneMatch(struckBehind).noneMatch(leftBehind);
    }

    @Test
    @DisplayName("the blow that ended the life a defender stepped in for is kept, though it has nobody on it still in that life")
    void theBlowThatEndedADefendedLifeIsKept() {
        // Bob attacks Carl, and Alice is told. A zombie kills Carl, and only then does Alice go for Bob.
        // Carl comes back, and a zombie kills him again. Alice kills Bob. She stepped in for a life
        // that was over; the zombie's first kill is what says so, and nobody answers for it.
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.DANA, Players.EVE)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.CARL, Players.DANA)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .kill(Players.ALICE, Players.BOB)
                .build().attacks());
        StepInNotice told = toldAtTheStart(Players.BOB, Players.CARL, Players.ALICE);
        FightDtoImp carried = played(hits.subList(0, 6), fight -> fight.addStepInNotice(told));
        carried.addAttack(hits.get(6));
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));
        whole.addStepInNotice(told);

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.BOB, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("what is left out, once its lives are past the horizon, is a hit with nobody on either end still in the life it was dealt in")
    void leavesOutTheHitsOfLivesThatAreOver() {
        List<AttackDto> hits = brawlPastTheHorizon();
        FightDtoImp carried = played(hits);

        Assertions.assertThat(carried.attacks()).extracting(CarriedFightTest::describe).containsExactly(
                // Carl's blow on Dana: Dana has not died, so it is of her present life.
                "CARL>DANA",
                // Eve's blow on Carl: both have died since, but each life traded a hit with Dana's
                // present one. Were Dana killed next, it says whether Carl, stepping in for Eve, was
                // trading blows with her.
                "EVE>CARL",
                // Dana's blow on Eve: Dana's present life.
                "DANA>EVE",
                // The blow that last killed Eve marks where her life began.
                "CARL>EVE",
                "EVE>ALICE",
                // Alice's blow on Carl: two lives that each traded a hit with Dana's present one.
                "ALICE>CARL",
                "ALICE>BOB",
                "BOB>DANA",
                "DANA>ALICE",
                "CARL>BOB",
                "BOB>CARL",
                // The zombie's kill of Eve, past the horizon of every other life that ended: the
                // death that carried the fight on, and the blow that last killed her.
                "nobody>EVE");
    }

    @Test
    @DisplayName("a brawl whose rounds of deaths are further apart than a life is kept for does not grow by its whole history")
    void aLongBrawlDoesNotGrow() {
        Fights rounds = Fights.fight();
        for (int round = 0; round < 20; round++) {
            rounds.pause(PAST_THE_HORIZON_SECONDS)
                    .mobHit(Players.CARL, "ZOMBIE")
                    .melee(Players.ALICE, Players.BOB)
                    .kill(Players.ALICE, Players.BOB)
                    .melee(Players.BOB, Players.ALICE)
                    .kill(Players.BOB, Players.ALICE)
                    .mobKill(Players.CARL, "ZOMBIE");
        }
        List<AttackDto> twenty = List.copyOf(rounds.build().attacks());

        FightDtoImp afterTwo = played(twenty.subList(0, 12));
        FightDtoImp afterTwenty = played(twenty);

        Assertions.assertThat(afterTwenty.attacks()).hasSameSizeAs(afterTwo.attacks());
        Assertions.assertThat(afterTwenty.attacks()).hasSizeLessThan(8);
    }

    @Test
    @DisplayName("a brawl of deaths close together holds the lives being lived, not every life of the last hour")
    void aBrawlHoldsTheLivesBeingLived() {
        Fights rounds = Fights.fight();
        for (int round = 0; round < 20; round++) {
            rounds.mobHit(Players.CARL, "ZOMBIE")
                    .melee(Players.ALICE, Players.BOB)
                    .kill(Players.ALICE, Players.BOB)
                    .melee(Players.BOB, Players.ALICE)
                    .kill(Players.BOB, Players.ALICE)
                    .mobKill(Players.CARL, "ZOMBIE");
        }
        rounds.pause(PAST_THE_HORIZON_SECONDS).mobHit(Players.CARL, "ZOMBIE").mobKill(Players.CARL, "ZOMBIE");
        List<AttackDto> hits = List.copyOf(rounds.build().attacks());

        FightDtoImp within = played(hits.subList(0, 120));
        FightDtoImp past = played(hits);

        // Harm a life left behind can still land, but whatever it lands on is a life being lived, and
        // nothing of the life that left it is read unless it traded a hit with one: a burn needs no
        // earlier hit of the life that lit it.
        Assertions.assertThat(within.attacks()).as("forty deaths within the hour").hasSizeLessThan(8);
        Assertions.assertThat(past.attacks()).as("an hour and more later").hasSizeLessThan(8);
    }

    /**
     * Alice's wolf opens on Bob, and Carl kills the wolf. A zombie kills Alice, and one kills Carl;
     * Alice, back, hits Carl; a zombie kills Bob, Carl hits him once he is back, and a zombie kills
     * Carl again. Then an arrow Bob loosed before he died lands on Alice: it carries her wolf's fight
     * on into the life she came back to. She hits Bob, and he kills her. Her wolf opened that exchange,
     * so Bob was defending. At Carl's last death nothing on record said the wolf's fight would carry
     * on, and its bite has to be kept for it, though nobody on it is in that life any more, everybody
     * has been seen back, and the wolf is dead.
     */
    @Test
    @DisplayName("a wolf's fight that may yet carry its owner on is kept while the opponent's life can still be written")
    void aPetsFightStillWaitingIsKept() {
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .petKilled(Players.CARL, REX, Players.ALICE)
                .mobKillFor(Players.ALICE, "ZOMBIE", 20.0)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .melee(Players.ALICE, Players.CARL)
                .mobKillFor(Players.BOB, "ZOMBIE", 20.0)
                .melee(Players.CARL, Players.BOB)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .shot(Players.BOB, Players.ALICE).ofAnEarlierLife()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .build().attacks());
        FightDtoImp carried = played(hits.subList(0, hits.size() - 1));
        carried.addAttack(hits.getLast());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.ALICE, Players.BOB, RULE)).as("whole").isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.ALICE, Players.BOB, RULE)).as("carried").isTrue();
    }

    /**
     * Alice's wolf opens on Bob. A zombie kills Alice; back, she hits Bob, which carries her wolf's
     * fight on into that life. Zombies kill Bob, then Alice again, and Carl hits each once they are
     * back, and a zombie kills Carl. An arrow Bob loosed before he died kills Alice. The wolf's fight
     * carried on into her second life, not her third, so in the third Bob
     * opened on her. The wolf lives, so its bite is kept; let go of the hit that carried it on, and the
     * arrow would read as the hit that carries the wolf's fight on into her third life.
     */
    @Test
    @DisplayName("both hits a wolf's fight carries on by are kept together: kept alone, the bite would carry on into the wrong life")
    void aCarrysTwoHitsAreKeptTogether() {
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .mobKillFor(Players.ALICE, "ZOMBIE", 20.0)
                .melee(Players.ALICE, Players.BOB)
                .mobKillFor(Players.BOB, "ZOMBIE", 20.0)
                .melee(Players.CARL, Players.BOB)
                .mobKillFor(Players.ALICE, "ZOMBIE", 20.0)
                .melee(Players.CARL, Players.ALICE)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .shotKill(Players.BOB, Players.ALICE).ofAnEarlierLife()
                .build().attacks());
        FightDtoImp carried = played(hits.subList(0, hits.size() - 1));
        carried.addAttack(hits.getLast());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.ALICE, Players.BOB, RULE)).as("whole").isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.ALICE, Players.BOB, RULE)).as("carried").isFalse();
    }

    /**
     * Alice is told she may defend Carl from Bob, and a zombie kills her. Nearly two hours later a
     * zombie kills her again, and the blow that ended her first life is let go. A minute more, and her
     * first life ended longer ago than anything can still be written of it: the notice goes. Read off
     * the hits the fight kept, her first life would have seemed to end at her second death, and the
     * notice would be kept another two hours, and so on for ever.
     */
    @Test
    @DisplayName("when a life ended is held by the fight, not read again off the hits it kept: a notice of it goes in time")
    void theEndOfALifeIsHeldNotReadOffWhatWasKept() {
        long almostTheHorizon = FightPrune.KEPT_AFTER_A_LIFE.toSeconds() - 10L;
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .mobKillFor(Players.ALICE, "ZOMBIE", 20.0)
                .pause(almostTheHorizon)
                .mobKillFor(Players.ALICE, "ZOMBIE", 20.0)
                .pause(70)
                .melee(Players.BOB, Players.CARL)
                .mobKillFor(Players.DANA, "ZOMBIE", 20.0)
                .build().attacks());
        StepInNotice told = toldAtTheStart(Players.BOB, Players.CARL, Players.ALICE);

        Assertions.assertThat(played(hits.subList(0, 3), fight -> fight.addStepInNotice(told)).stepInNotices())
                .as("within the horizon of her first death").hasSize(1);
        Assertions.assertThat(played(hits, fight -> fight.addStepInNotice(told)).stepInNotices()).as("past it").isEmpty();
    }

    /**
     * The sixth review's seed 601, round ten. Alice's wolf bites Bob; Carl kills Alice and Dana her
     * wolf. Bob hits Alice, back, which carries her wolf's fight on into that life; she burns him to
     * death. Bob, back, misses her; a burn of her first life lands on him; his wolf kills her; a blast
     * Carl set off kills Bob. Alice's first two lives are one exchange with Bob's second, which he
     * opened: she was defending. The two hits that carry her first life on are between lives that are
     * over, and are kept while both of her lives are read.
     */
    @Test
    @DisplayName("a carry between two lives of a participant's, each traded with a life being lived, is kept with them")
    void aCarryBetweenAParticipantsLivesIsKept() {
        UUID bobsWolf = UUID.nameUUIDFromBytes("bobs-wolf".getBytes(StandardCharsets.UTF_8));
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .pause(1)
                .blastKillFor(Players.CARL, Players.ALICE, 2.0)
                .petKilled(Players.DANA, REX, Players.ALICE).whileItsOwnerIsDead()
                .pause(6)
                .melee(Players.BOB, Players.ALICE)
                .pause(5)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .pause(1)
                .miss(Players.BOB, Players.ALICE)
                .pause(3)
                .blastFor(Players.DANA, Players.ALICE, 2.0)
                .pause(5)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0).leftBehind(1)
                .pause(3)
                .petKill(bobsWolf, Players.BOB, Players.ALICE, 2.0)
                .pause(12)
                .blastKillFor(Players.ALICE, Players.CARL, 2.0)
                .blastKillFor(Players.CARL, Players.BOB, 2.0).leftBehind(1)
                .build().attacks());
        FightDtoImp carried = played(hits.subList(0, hits.size() - 1));
        carried.addAttack(hits.getLast());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.BOB, Players.ALICE, RULE)).as("whole").isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.BOB, Players.ALICE, RULE)).as("carried").isTrue();
    }

    /**
     * The sixth review's seed 602, round ten. Alice shoots Bob dead; Bob, back, kills her wolf, strikes
     * her other wolf and burns her to death. Alice, back, burns him, which carries her second wolf's
     * fight on into that life; Dana kills her; back again, she blasts Bob; Carl kills her second wolf;
     * a burn Dana left kills Alice. Bob was defending himself: in Alice's third life she opened on him.
     * The wolf's death is kept as the blow that last killed it, and is a hit of the same fight: kept
     * without the hit that carried that fight on, the blast would have read as the hit that carries
     * it on into her third life.
     */
    @Test
    @DisplayName("a carry's hits are kept while any hit of its pet's fight is: a wolf's death kept alone moves the carry")
    void aCarrysHitsAreKeptWhileAnyHitOfItsFightIs() {
        UUID secondWolf = UUID.nameUUIDFromBytes("second-rex".getBytes(StandardCharsets.UTF_8));
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .shotKill(Players.ALICE, Players.BOB)
                .petKilled(Players.BOB, REX, Players.ALICE)
                .hitOnPet(Players.BOB, secondWolf, Players.ALICE)
                .hazardKill(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .shotKill(Players.DANA, Players.ALICE)
                .blastFor(Players.ALICE, Players.BOB, 2.0)
                .petKilled(Players.CARL, secondWolf, Players.ALICE)
                .diedUnseen(Players.BOB)
                .blastKillFor(Players.BOB, Players.DANA, 2.0)
                .hazardKill(Players.DANA, Players.ALICE, Hazard.FIRE, 1.0).leftBehind(1)
                .build().attacks());
        FightDtoImp carried = FightDtoImp.start(TimestampDto.of(firstAt(hits)), id("live"));
        for (AttackDto hit : hits.subList(0, hits.size() - 1)) {
            carried.addAttack(hit);
            if (hit.wasLethal()) {
                carried = carried.goneOnAfterADeathThatOpensNoCase(hit.victimUniqueIdentifier());
            }
        }
        carried.addAttack(hits.getLast());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.ALICE, Players.BOB, RULE)).as("whole").isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.ALICE, Players.BOB, RULE)).as("carried").isTrue();
    }

    /**
     * The sixth review's seed 604, round ten. Dana shoots Alice; both die where the fight does not
     * see. Carl is told, in his first life, that he may defend Alice's second from Dana's second. Carl
     * kills Alice's wolf; Dana strikes her other wolf; Carl burns Dana; the wolf kills her. Carl stepped
     * in while told. The notice names lives of Dana's and Alice's later than any this fight has seen
     * them in when the first wolf dies, and is kept: they are the lives the two are in.
     */
    @Test
    @DisplayName("a notice of lives later than any the fight has seen is kept: they are the lives being lived")
    void aNoticeOfLivesNotSeenYetIsKept() {
        UUID secondWolf = UUID.nameUUIDFromBytes("second-rex".getBytes(StandardCharsets.UTF_8));
        Fights fixture = Fights.fight()
                .shot(Players.DANA, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .diedUnseen(Players.DANA)
                .told(Players.DANA, Players.ALICE, Players.CARL)
                .petKilled(Players.CARL, REX, Players.ALICE).whileItsOwnerIsDead()
                .hitOnPet(Players.DANA, secondWolf, Players.ALICE)
                .hazard(Players.CARL, Players.DANA, Hazard.FIRE, 1.0)
                .petKill(secondWolf, Players.ALICE, Players.DANA, 2.0);
        FightDtoImp whole = fixture.build();
        List<AttackDto> hits = List.copyOf(whole.attacks());
        List<StepInNotice> notices = List.copyOf(whole.stepInNotices());
        FightDtoImp carried = FightDtoImp.start(TimestampDto.of(firstAt(hits)), id("live"));
        notices.forEach(carried::addStepInNotice);
        for (AttackDto hit : hits.subList(0, hits.size() - 1)) {
            carried.addAttack(hit);
            if (hit.wasLethal()) {
                carried = carried.goneOnAfterADeathThatOpensNoCase(hit.victimUniqueIdentifier());
            }
        }
        carried.addAttack(hits.getLast());

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.DANA, Players.CARL, RULE)).as("whole").isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.DANA, Players.CARL, RULE)).as("carried").isTrue();
    }

    /**
     * Q7, the seventh review. Dana burns Bob to death; his wolf bites her for the life that ended; she
     * blasts him; Alice burns Dana to death; Bob dies where the fight does not see; Dana strikes his
     * wolf while he is dead; an arrow of Dana's first life hits Bob; Carl kills the wolf; a burn of
     * Bob's first life lands on Dana; Carl kills her. Bob was defending himself. The wolf's bite and
     * Dana's blast are between two lives that are over and that each traded a hit with a present one,
     * and no notice names them: they are kept all the same.
     */
    @Test
    @DisplayName("Q7: a hit between two lives that each traded with a present one is kept, a notice naming them or not")
    void q7AHitBetweenTwoLinkedLivesIsKept() {
        UUID bobsWolf = UUID.nameUUIDFromBytes("bobs-wolf".getBytes(StandardCharsets.UTF_8));
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .hazardKill(Players.DANA, Players.BOB, Hazard.FIRE, 1.0)
                .petBite(bobsWolf, Players.BOB, Players.DANA, 2.0).ofAnEarlierLife()
                .blastFor(Players.DANA, Players.BOB, 2.0)
                .hazardKill(Players.ALICE, Players.DANA, Hazard.FIRE, 1.0)
                .diedUnseen(Players.BOB)
                .hitOnPet(Players.DANA, bobsWolf, Players.BOB).whileItsOwnerIsDead()
                .shot(Players.DANA, Players.BOB).ofAnEarlierLife()
                .petKilled(Players.CARL, bobsWolf, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).leftBehind(2)
                .kill(Players.CARL, Players.DANA)
                .build().attacks());
        FightDtoImp carried = FightDtoImp.start(TimestampDto.of(firstAt(hits)), id("live"));
        for (int index = 0; index < hits.size() - 1; index++) {
            AttackDto hit = hits.get(index);
            if (index == 4) {
                // Bob's death the fight does not see, told as the recorder tells it.
                carried.lifeEnded(Players.BOB, 1, hits.get(3).timestamp().toEpochMilliUtc());
            }
            carried.addAttack(hit);
            if (hit.wasLethal()) {
                carried = carried.goneOnAfterADeathThatOpensNoCase(hit.victimUniqueIdentifier());
            }
        }
        carried.addAttack(hits.getLast());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.DANA, Players.BOB, RULE)).as("whole").isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.DANA, Players.BOB, RULE)).as("carried").isTrue();
    }

    /**
     * Q1, the seventh review. Alice hits Dana and dies where the fight does not see; the fight is
     * told, and her exchange with Dana is over. Bob kills Carl and the fight goes on, either way a fight
     * goes on: Alice's exchange with Dana stays over, and her next blow on Dana is a first blow.
     */
    @Test
    @DisplayName("Q1: a death the fight holds no blow for is not undone when the fight goes on after another death")
    void q1AnUnseenDeathIsNotUndoneByTheNextCarry() {
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.ALICE, Players.DANA)
                .melee(Players.BOB, Players.CARL)
                .kill(Players.BOB, Players.CARL)
                .build().attacks());
        for (boolean opensACase : new boolean[] {false, true}) {
            FightDtoImp fight = FightDtoImp.start(TimestampDto.of(firstAt(hits)), id("live"));
            fight.addAttack(hits.get(0));
            fight.addAttack(hits.get(1));
            fight.lifeEnded(Players.ALICE, 0, hits.get(1).timestamp().toEpochMilliUtc());
            fight.addAttack(hits.get(2));
            FightDtoImp after = opensACase ? fight.carriedOnAfter(Players.CARL, true).orElseThrow()
                    : fight.goneOnAfterADeathThatOpensNoCase(Players.CARL);

            Assertions.assertThat(after.hasExchanged(Players.ALICE, Players.DANA)).as("a case opened: %s", opensACase).isFalse();
            Assertions.assertThat(after.presentLifeOf(Players.ALICE)).hasValue(1);
        }
    }

    /**
     * P8, the sixth review's seed 603. Carl is told he may defend Alice from Dana. Dana hits Alice;
     * Alice shoots Carl dead, and dies where the fight does not see. Carl, back, misses Alice, and a
     * zombie kills him. A blast Carl set off two lives back kills Dana. He was trading blows with the one
     * he would have defended - she killed that life of his - so he was not defending her. The hit that
     * says so is between two lives that are over, and the notice that names them keeps it.
     */
    @Test
    @DisplayName("P8: the hit between a told defender's life and the defended's is kept while the notice is, two lives back")
    void p8TheHitBetweenTheToldIsKeptWhileTheNoticeIs() {
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.DANA, Players.ALICE)
                .shotKill(Players.ALICE, Players.CARL)
                .diedUnseen(Players.ALICE)
                .miss(Players.CARL, Players.ALICE)
                .mobKillFor(Players.CARL, "ZOMBIE", 2.0)
                .blastKillFor(Players.CARL, Players.DANA, 2.0).leftBehind(2)
                .build().attacks());
        StepInNotice told = toldAtTheStart(Players.DANA, Players.ALICE, Players.CARL);
        FightDtoImp carried = played(hits.subList(0, hits.size() - 1), fight -> fight.addStepInNotice(told));
        carried.addAttack(hits.getLast());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));
        whole.addStepInNotice(told);

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(whole, Players.DANA, RULE)).as("whole").isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(carried, Players.DANA, RULE)).as("carried").isFalse();
    }

    @Test
    @DisplayName("a defender who stepped in and then died keeps the notice that told her: carried on, she is still cleared")
    void aNoticeOutlivesItsBystander() {
        // Bob attacks Carl, Alice is told and steps in, and Bob kills her. Back, she is attacked by
        // Bob, hits back and kills him, her first life's exchange with him still going.
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build().attacks());
        FightDtoImp atBobsDeath = played(hits.subList(0, 5), fight -> fight.addStepInNotice(toldAtTheStart(Players.BOB, Players.CARL, Players.ALICE)));
        atBobsDeath.addAttack(hits.get(5));

        Assertions.assertThat(atBobsDeath.stepInNotices()).as("her death does not take the notice that told her").hasSize(1);
        Assertions.assertThat(SelfDefenceResolver.wasDefending(atBobsDeath, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("a brawl told of again and again, through death after death, does not grow by its notices")
    void noticesDoNotGrowABrawl() {
        FightDtoImp live = FightDtoImp.start(TimestampDto.of(1_735_689_600_000L), id("rounds"));
        int afterTwo = 0;
        for (int round = 0; round < 20; round++) {
            live = playRound(live, round, PAST_THE_HORIZON_SECONDS * 1_000L);
            if (round == 1) {
                afterTwo = live.stepInNotices().size();
            }
        }

        Assertions.assertThat(live.stepInNotices()).hasSize(afterTwo).hasSizeLessThan(2);
    }

    @Test
    @DisplayName("told again and again within the horizon, a brawl keeps one notice for each life of the bystander's still to be written about")
    void noticesWithinTheHorizonGrowByDeaths() {
        FightDtoImp live = FightDtoImp.start(TimestampDto.of(1_735_689_600_000L), id("rounds"));
        for (int round = 0; round < 20; round++) {
            live = playRound(live, round, 10_000L);
        }
        int within = live.stepInNotices().size();
        live = playRound(live, 20, PAST_THE_HORIZON_SECONDS * 1_000L * 21);

        Assertions.assertThat(within).as("no more than one a death of his").isLessThanOrEqualTo(20).isGreaterThan(1);
        Assertions.assertThat(live.stepInNotices()).as("once they are past").hasSizeLessThan(2);
    }

    @Test
    @DisplayName("a notice of a life that ended is kept for twice the recorder's hour, against a clock change, and let go after")
    void aNoticeOfAnEndedLifeIsKeptForTwiceTheHour() {
        StepInNotice told = new StepInNotice(Players.DANA, Players.BOB, Players.CARL, 0L, Optional.of(new StepInNotice.Lives(0, 0, 0)));
        long start = 1_735_689_600_000L;
        FightDtoImp fight = FightDtoImp.start(TimestampDto.of(start), id("hours"));
        fight.addAttack(blow(start, Players.DANA, Players.BOB, 0, 0, false));
        fight.addStepInNotice(told);
        fight.addAttack(creatureKill(start + 1_000L, Players.CARL, 0));
        fight = fight.carriedOnAfter(Players.CARL, true).orElseThrow();

        long ninetyMinutes = PlayerLives.HORIZON.toMillis() * 3 / 2;
        fight.addAttack(blow(start + ninetyMinutes, Players.DANA, Players.BOB, 0, 0, false));
        fight.addAttack(creatureKill(start + ninetyMinutes + 1_000L, Players.EVE, 0));
        FightDtoImp afterNinetyMinutes = fight.carriedOnAfter(Players.EVE, true).orElseThrow();
        long pastTwiceTheHour = FightPrune.KEPT_AFTER_A_LIFE.toMillis() + 10_000L;
        afterNinetyMinutes.addAttack(blow(start + pastTwiceTheHour, Players.DANA, Players.BOB, 0, 0, false));
        afterNinetyMinutes.addAttack(creatureKill(start + pastTwiceTheHour + 1_000L, Players.EVE, 1));
        FightDtoImp afterTwiceTheHour = afterNinetyMinutes.carriedOnAfter(Players.EVE, true).orElseThrow();

        Assertions.assertThat(afterNinetyMinutes.stepInNotices()).as("between the hour and twice it").containsExactly(told);
        Assertions.assertThat(afterTwiceTheHour.stepInNotices()).isEmpty();
    }

    /**
     * Bob attacks Carl, and Alice is told and steps in. Dana kills Bob; his wolf fights Alice on, and
     * Bob, back at once, carries that fight on. It goes on, blow by blow, for two and a half hours;
     * then a zombie kills Eve, and Alice kills Bob. His two lives are one exchange with her, opened
     * by the life the notice names, which ended long past its own horizon. The notice is kept while
     * his pet's fight carries that life on, and the fight as production holds it agrees with the
     * whole: she stepped in, and is cleared.
     */
    @Test
    @DisplayName("a notice of a life a pet's fight carries on is kept however long the fight goes on: the step-in it proves is still read")
    void aNoticeOfALifeAPetCarriesOnIsKept() {
        Fights fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.ALICE, 1.0).ofAnEarlierLife()
                .melee(Players.BOB, Players.ALICE);
        for (int blow = 0; blow < 450; blow++) {
            fight.pause(19).melee(blow % 2 == 0 ? Players.ALICE : Players.BOB, blow % 2 == 0 ? Players.BOB : Players.ALICE);
        }
        List<AttackDto> hits = List.copyOf(fight.mobKillFor(Players.EVE, "ZOMBIE", 20.0).kill(Players.ALICE, Players.BOB).build().attacks());
        StepInNotice told = new StepInNotice(Players.BOB, Players.CARL, Players.ALICE, 0L, Optional.of(new StepInNotice.Lives(0, 0, 0)));

        FightDtoImp carried = played(hits.subList(0, hits.size() - 1), live -> live.addStepInNotice(told));
        carried.addAttack(hits.getLast());
        FightDtoImp whole = new FightDtoImp(TimestampDto.of(firstAt(hits)), TimestampDto.of(firstAt(hits)), hits, PLAYERS, id("whole"));
        whole.addStepInNotice(told);

        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.BOB, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    /**
     * One round: Dana, who lives through every round, opens on Bob, and Carl is told; zombies kill
     * Bob and then Carl. Bob and Carl die once a round, so the next round is of their next lives, and
     * each round's notice tells a life of Carl's that ends without his stepping in.
     */
    private static FightDtoImp playRound(FightDtoImp fight, int life, long apartMs) {
        long at = 1_735_689_600_000L + life * apartMs;
        // A zombie bites Eve, who lives through it all, so each death leaves a fight to carry on.
        AttackDto bite = EntityAttackDto.of(TimestampDto.of(at - 500L), Players.EVE, HERE, true, 1.0D, false, "ZOMBIE");
        ((RecordedAttack) bite).answeredByNobody(Players.EVE, Lawfulness.CRIME);
        ((RecordedAttack) bite).inLives(0, 0);
        fight.addAttack(bite);
        fight.addAttack(blow(at, Players.DANA, Players.BOB, 0, life, false));
        fight.addStepInNotice(new StepInNotice(Players.DANA, Players.BOB, Players.CARL, at, Optional.of(new StepInNotice.Lives(0, life, life))));
        fight.addAttack(creatureKill(at + 1_000L, Players.BOB, life));
        FightDtoImp afterBob = fight.carriedOnAfter(Players.BOB, true).orElseThrow();
        afterBob.addAttack(creatureKill(at + 2_000L, Players.CARL, life));
        return afterBob.carriedOnAfter(Players.CARL, true).orElseThrow();
    }

    private static AttackDto creatureKill(long at, UUID victim, int victimLife) {
        AttackDto kill = EntityAttackDto.of(TimestampDto.of(at), victim, HERE, true, 20.0D, true, "ZOMBIE");
        ((RecordedAttack) kill).answeredByNobody(victim, Lawfulness.CRIME);
        ((RecordedAttack) kill).inLives(0, victimLife);
        return kill;
    }

    private static AttackDto blow(long at, UUID attacker, UUID victim, int attackerLife, int victimLife, boolean kills) {
        WeaponAttackDto blow = WeaponAttackDto.of(TimestampDto.of(at), attacker, victim, HERE, true, kills ? 20.0D : 2.0D, kills, SWORD);
        ((RecordedAttack) blow).answers(attacker, victim, Lawfulness.CRIME);
        ((RecordedAttack) blow).inLives(attackerLife, victimLife);
        return blow;
    }

    /**
     * P3 of the fourth review. Bob opens on Alice, and Carl is told. A zombie kills Carl before he has
     * done anything; then his arrow, loosed before, kills Bob. Carl stepped in, in the life the zombie
     * ended. The notice is kept through his death, by either path a fight is carried on by: his life
     * that ended can still deliver what it left behind, as it does here.
     */
    @Test
    @DisplayName("a told bystander who dies before acting keeps the notice: his arrow from the life that ended kills the attacker, and he is cleared")
    void aNoticeOutlivesABystanderWhoDiedBeforeActing() {
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .build().attacks());
        StepInNotice told = new StepInNotice(Players.BOB, Players.ALICE, Players.CARL, 0L, Optional.of(new StepInNotice.Lives(0, 0, 0)));
        AttackDto arrow = ProjectileAttackDto.of(TimestampDto.of(lastAt(hits) + 1_000L), Players.CARL, Players.BOB, HERE, true, 20.0D, true,
                SWORD, SWORD, 12.0D, 0.0D, 0.0D);
        ((RecordedAttack) arrow).answers(Players.CARL, Players.BOB, Lawfulness.CRIME);
        // Loosed in the life the zombie ended.
        ((RecordedAttack) arrow).inLives(0, 0);

        FightDtoImp carried = played(hits.subList(0, 2), fight -> fight.addStepInNotice(told));
        carried.addAttack(arrow);
        FightDtoImp noCaseOpened = FightDtoImp.start(TimestampDto.of(firstAt(hits)), id("no case"));
        noCaseOpened.addStepInNotice(told);
        noCaseOpened.addAttack(hits.get(0));
        noCaseOpened.addAttack(hits.get(1));
        noCaseOpened = noCaseOpened.goneOnAfterADeathThatOpensNoCase(Players.CARL);
        noCaseOpened.addAttack(arrow);

        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.BOB, Players.CARL, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(noCaseOpened, Players.BOB, Players.CARL, RULE)).isTrue();
    }

    /** The fight as production plays it: each hit added, and each death carried on from. */
    private static FightDtoImp played(List<AttackDto> hits) {
        return played(hits, _ -> { });
    }

    /** As {@link #played(List)}, with what the fight is told before its first hit. */
    private static FightDtoImp played(List<AttackDto> hits, Consumer<FightDtoImp> toldFirst) {
        FightDtoImp live = FightDtoImp.start(TimestampDto.of(firstAt(hits)), id("live"));
        toldFirst.accept(live);
        for (AttackDto hit : hits) {
            live.addAttack(hit);
            live.addInvolvedPlayer(hit.victimUniqueIdentifier());
            if (hit instanceof AttackerAttackDto dealt) {
                live.addInvolvedPlayer(dealt.attackerUniqueIdentifier());
            }
            if (hit.wasLethal()) {
                live = live.carriedOnAfter(hit.victimUniqueIdentifier(), true).orElseThrow();
            }
        }
        return live;
    }

    /** Everybody told they may defend anybody from anybody, so only the hits decide who stepped in. */
    private static void everybodyTold(FightDtoImp fight) {
        PLAYERS.stream()
                .flatMap(attacker -> PLAYERS.stream().map(victim -> List.of(attacker, victim)))
                .flatMap(pair -> PLAYERS.stream().map(bystander -> List.of(pair.get(0), pair.get(1), bystander)))
                .filter(triple -> triple.stream().distinct().count() == 3)
                .forEach(triple -> fight.addStepInNotice(toldAtTheStart(triple.get(0), triple.get(1), triple.get(2))));
    }

    /** A notice told before the first hit, when each of the three was in their first life. */
    private static StepInNotice toldAtTheStart(UUID attacker, UUID victim, UUID bystander) {
        return new StepInNotice(attacker, victim, bystander, 0L, Optional.of(new StepInNotice.Lives(0, 0, 0)));
    }

    /** Every question the rules answer about the lives in play, as lines to compare. */
    private static List<String> verdicts(FightDtoImp fight, long lastAt) {
        List<String> lines = new ArrayList<>();
        for (UUID deceased : PLAYERS) {
            killers(deceased).forEach(killer -> lines.addAll(deathVerdicts(fight, deceased, killer, lastAt)));
            PLAYERS.stream().filter(victim -> !victim.equals(deceased))
                    .forEach(victim -> lines.addAll(stepInVerdicts(fight, deceased, victim, lastAt)));
        }
        Server server = Mockito.mock(Server.class);
        PLAYERS.forEach(player -> Mockito.when(server.getPlayer(player)).thenReturn(Mockito.mock(Player.class)));
        FightManagerImp manager = new FightManagerImp();
        manager.addFight(fight);
        PLAYERS.forEach(player -> lines.add("in combat " + Players.nameOf(player) + " "
                + CombatState.isInCombat(manager, () -> FightLimits.DEFAULT, server, player)));
        return lines;
    }

    /** Somebody else, or a creature, as whoever kills this player next. */
    private static Stream<Optional<UUID>> killers(UUID deceased) {
        return Stream.concat(PLAYERS.stream().filter(killer -> !killer.equals(deceased)).map(Optional::of), Stream.of(Optional.empty()));
    }

    private static List<String> deathVerdicts(FightDtoImp fight, UUID deceased, Optional<UUID> killer, long lastAt) {
        AttackDto blow = killer
                .<AttackDto>map(by -> WeaponAttackDto.of(TimestampDto.of(lastAt + 1_000L), by, deceased, HERE, true, 4.0D, true, SWORD))
                .orElseGet(() -> EntityAttackDto.of(TimestampDto.of(lastAt + 1_000L), deceased, HERE, true, 4.0D, true, "ZOMBIE"));
        FightDtoImp next = withOneMore(fight, blow);
        String death = Players.nameOf(deceased) + " by " + killer.map(Players::nameOf).orElse("a zombie");
        List<String> lines = new ArrayList<>();
        lines.add("named " + death + " " + names(CaseAttribution.resolvePerpetratorIds(next, deceased, RULE).stream()));
        lines.add("credit " + death + " " + KillCredit.read(next, deceased, RULE)
                .map(credit -> names(credit.killers().stream().sorted()) + "/" + credit.killer().map(Players::nameOf).orElse("-"))
                .orElse("none"));
        lines.add("self-defence " + death + " " + SelfDefenceResolver.isSelfDefence(next, deceased, RULE));
        lines.add("file " + death + " " + CaseAttribution.attacksInvolving(next, deceased).stream().map(CarriedFightTest::describe).toList());
        lines.add("parties " + death + " " + names(CaseAttribution.caseParticipantIds(next, deceased).stream().sorted()));
        PLAYERS.forEach(participant -> lines.add("defending " + death + " " + Players.nameOf(participant) + " "
                + SelfDefenceResolver.wasDefending(next, deceased, participant, RULE)));
        return lines;
    }

    private static List<String> stepInVerdicts(FightDtoImp fight, UUID attacker, UUID victim, long lastAt) {
        FightDtoImp opened = withOneMore(fight,
                WeaponAttackDto.of(TimestampDto.of(lastAt + 1_000L), attacker, victim, HERE, true, 4.0D, false, SWORD));
        return PLAYERS.stream()
                .filter(bystander -> !bystander.equals(attacker) && !bystander.equals(victim))
                .map(bystander -> "may step in " + Players.nameOf(attacker) + ">" + Players.nameOf(victim) + " "
                        + Players.nameOf(bystander) + " " + SelfDefenceResolver.mayStepIn(opened, attacker, victim, bystander, RULE))
                .toList();
    }

    private static FightDtoImp withOneMore(FightDtoImp fight, AttackDto more) {
        List<AttackDto> attacks = new ArrayList<>(fight.attacks());
        attacks.add(more);
        FightDtoImp next = new FightDtoImp(fight.fightStart(), fight.fightEnd(), attacks, fight.involvedPlayers(), fight.fightUniqueIdentifier());
        fight.stepInNotices().forEach(next::addStepInNotice);
        return next;
    }

    private static String names(Stream<UUID> players) {
        return String.join(",", players.map(Players::nameOf).toList());
    }

    private static String describe(AttackDto attack) {
        String by = attack instanceof AttackerAttackDto dealt ? Players.nameOf(dealt.attackerUniqueIdentifier()) : "nobody";
        return by + ">" + Players.nameOf(attack.victimUniqueIdentifier());
    }

    private static long firstAt(List<AttackDto> hits) {
        return hits.get(0).timestamp().toEpochMilliUtc();
    }

    private static long lastAt(List<AttackDto> hits) {
        return hits.get(hits.size() - 1).timestamp().toEpochMilliUtc();
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
