package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.Openers;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.HitLives;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Three properties of the self-defence rule, each over thousands of seeded random fights built from
 * the production attack types: four players, two of them with wolves and one of those with two,
 * melee, misses, shots, fire, bites, blows on pets, creatures, lawful hits and lawful bites (a duel, consent or the place), lulls of
 * seconds, of minutes and of hours, notices, deaths seen and unseen, and harm left behind by the dead,
 * up to two deaths back. What the recorder can write is kept to its horizon: harm left behind, and a
 * pet's bite or a blow on it for an owner who is dead, are of a life only within the horizon of the
 * death that ended it.
 * <ul>
 *   <li>A fight with no death before the one judged gives the same verdicts recorded with lives as
 *       stored before them: lives only ever matter across a death.</li>
 *   <li>A fight whose deciding blows say nothing of lives is judged as one stored before lives were
 *       kept, whatever its other hits say.</li>
 *   <li>Every death judged on the fight as production holds it - carried on, and pruned, at each
 *       death before it - gives the same verdicts as the whole list of hits and every notice told.</li>
 * </ul>
 */
class SelfDefenceFencesTest {

    private static final UUID A = Players.ALICE;
    private static final UUID B = Players.BOB;
    private static final UUID C = Players.CARL;
    private static final UUID WOLF_A = Players.named("wolf-of-alice");
    private static final UUID WOLF_A2 = Players.named("second-wolf-of-alice");
    private static final UUID WOLF_B = Players.named("wolf-of-bob");
    private static final UUID D = Players.DANA;
    private static final List<UUID> PLAYERS = List.of(A, B, C, D);
    private static final List<UUID> DECEASED = List.of(A, B, C, D, WOLF_A, WOLF_A2, WOLF_B);
    private static final List<AttributionRule> RULES = List.of(
            new AttributionRule(30_000L, 0.8D, true),
            new AttributionRule(30_000L, 0.8D, false),
            new AttributionRule(10_000L, 0.5D, true),
            new AttributionRule(0L, 0.5D, true),
            // With a grace after the defended's death, as the shipped file has, and one as long as the window.
            AttributionRule.DEFAULT,
            new AttributionRule(10_000L, 0.5D, true, 10_000L));

    @Test
    @DisplayName("with no death before the one judged, a fight recorded with lives is judged as one stored before them")
    void withNoEarlierDeathLivesChangeNothing() {
        int compared = 0;
        for (long seed = 1; seed <= 5_000; seed++) {
            Script script = Script.random(new Random(seed), false);
            if (!script.hasADeath()) {
                continue;
            }
            FightDto recorded = script.fight(Fights.fight()).build();
            FightDto notRecorded = script.fight(Fights.fight()).livesNotRecorded().build();
            // Who is told is left out: recorded, telling is the judgement asked in advance (fence v),
            // and stored before lives it is the telling it always was.
            Assertions.assertThat(differences(deathVerdicts(recorded), deathVerdicts(notRecorded))).as("seed %s: %s", seed, script).isEmpty();
            compared++;
        }
        Assertions.assertThat(compared).as("fights compared").isGreaterThan(3_000);
    }

    /**
     * Fence v. At every blow of thousands of random fights recorded with lives where routing tells
     * anybody - a first blow between the two, or a blow of an exchange a bystander was told of in a
     * life of theirs that has ended - everybody near who would be told they may step in, told and
     * striking the attacker dead at that moment, a second later or five seconds later with no hit
     * between, is cleared; and the player struck by a first blow, told they may defend themselves and
     * striking the same way, is judged to have. A telling is a promise, and this is the promise kept.
     */
    @Test
    @DisplayName("everybody told they may step in, or defend themselves, who strikes the attacker dead at once is cleared")
    void everyTellingIsKept() {
        int[] kept = {0, 0};
        for (long seed = 1; seed <= 2_000; seed++) {
            Script script = Script.random(new Random(seed), true);
            FightDto built = script.fight(Fights.fight()).build();
            List<AttackDto> hits = List.copyOf(built.attacks());
            List<StepInNotice> notices = List.copyOf(built.stepInNotices());
            long id = seed;
            IntStream.range(0, hits.size()).forEach(index -> {
                FightDtoImp upTo = new FightDtoImp(TimestampDto.of(1_735_689_600_000L), TimestampDto.of(1_735_689_600_000L),
                        hits.subList(0, index + 1), PLAYERS, UUID.randomUUID());
                long at = hits.get(index).timestamp().toEpochMilliUtc();
                notices.stream().filter(notice -> notice.toldAtEpochMs() <= at).forEach(upTo::addStepInNotice);
                FightDtoImp before = new FightDtoImp(TimestampDto.of(1_735_689_600_000L), TimestampDto.of(1_735_689_600_000L),
                        hits.subList(0, index), PLAYERS, UUID.randomUUID());
                RULES.forEach(rule -> {
                    boolean first = aFirstBlow(before, hits.get(index), rule);
                    kept[0] += promisesToStepInKept(upTo, rule, id, first);
                    kept[1] += first ? promiseOfSelfDefenceKept(upTo, rule, id) : 0;
                });
            });
        }
        Assertions.assertThat(kept[0]).as("tellings that one may step in").isGreaterThan(5_000);
        Assertions.assertThat(kept[1]).as("tellings that one may defend oneself").isGreaterThan(5_000);
    }

    /** Whether routing takes this blow, on the fight as it stood before it, as the first between the two. */
    private static boolean aFirstBlow(FightDtoImp before, AttackDto blow, AttributionRule rule) {
        return before.isOfPresentLives(blow) && blow.answeringAttacker()
                .filter(attacker -> !attacker.equals(blow.answeringVictim()) && !before.hasExchanged(attacker, blow.answeringVictim()))
                .isPresent()
                && !before.continuesAPetsFight(blow, rule.windowMs());
    }

    /**
     * Whether a bystander would be told of this blow: at a first blow anybody near is asked, and at a
     * later one only somebody told of this exchange in a life of theirs that has ended.
     */
    private static boolean asked(FightDtoImp fight, AttackDto blow, UUID attacker, UUID bystander, boolean first) {
        if (first) {
            return true;
        }
        int life = HitLives.present(fight.attacks(), bystander).orElse(0);
        List<StepInNotice> ofThisExchange = fight.stepInNotices().stream()
                .filter(notice -> notice.attacker().equals(attacker) && notice.victim().equals(blow.answeringVictim()) && notice.bystander().equals(bystander))
                .filter(notice -> notice.lives().filter(told -> told.attackerLife() == blow.attackerLife().getAsInt()
                        && told.victimLife() == blow.victimSideLife().getAsInt()).isPresent())
                .toList();
        return !ofThisExchange.isEmpty() && ofThisExchange.stream().noneMatch(notice -> notice.lives().orElseThrow().bystanderLife() == life);
    }

    /** How many near this blow are told they may step in, having checked each would be cleared. */
    private static int promisesToStepInKept(FightDtoImp fight, AttributionRule rule, long seed, boolean first) {
        AttackDto opening = List.copyOf(fight.attacks()).getLast();
        if (!aBlowOfTheLivesBeingLived(fight, opening) || !Openers.BY_REASON.opens(opening) || !(opening instanceof AttackerAttackDto dealt)) {
            return 0;
        }
        UUID attacker = dealt.attackerUniqueIdentifier();
        List<UUID> told = PLAYERS.stream()
                .filter(bystander -> !bystander.equals(attacker) && !bystander.equals(opening.answeringVictim())
                        && !opening.answeringAttacker().equals(Optional.of(bystander)))
                .filter(bystander -> asked(fight, opening, attacker, bystander, first))
                .filter(bystander -> SelfDefenceResolver.mayStepIn(fight, attacker, opening.answeringVictim(), bystander, rule))
                .toList();
        told.forEach(bystander -> AT_ONCE_AND_SOON.forEach(delayMs -> {
            int life = HitLives.present(fight.attacks(), bystander).orElse(0);
            FightDtoImp steppedIn = struckDead(fight, opening, attacker, bystander, life, delayMs);
            steppedIn.addStepInNotice(new StepInNotice(attacker, opening.answeringVictim(), bystander, opening.timestamp().toEpochMilliUtc(),
                    Optional.of(new StepInNotice.Lives(opening.attackerLife().getAsInt(), opening.victimSideLife().getAsInt(), life))));
            Assertions.assertThat(SelfDefenceResolver.wasDefending(steppedIn, attacker, bystander, rule))
                    .as("seed %s, %s told and stepping in %s ms later, %s: %s", seed, Players.nameOf(bystander), delayMs, rule,
                            steppedIn.attacks().size())
                    .isTrue();
        }));
        return told.size();
    }

    /** Whether the player struck by this blow is told they may defend themselves, having checked they would be judged so. */
    private static int promiseOfSelfDefenceKept(FightDtoImp fight, AttributionRule rule, long seed) {
        AttackDto opening = List.copyOf(fight.attacks()).getLast();
        if (!aBlowOfTheLivesBeingLived(fight, opening) || !Openers.BY_REASON.opens(opening) || !(opening instanceof AttackerAttackDto dealt)
                || !opening.victimUniqueIdentifier().equals(opening.answeringVictim())
                || !SelfDefenceResolver.mayDefendThemselves(fight, dealt.attackerUniqueIdentifier(), rule)) {
            return 0;
        }
        UUID victim = opening.answeringVictim();
        AT_ONCE_AND_SOON.forEach(delayMs -> {
            FightDtoImp struckBack = struckDead(fight, opening, dealt.attackerUniqueIdentifier(), victim,
                    opening.victimSideLife().getAsInt(), delayMs);
            Assertions.assertThat(SelfDefenceResolver.wasDefending(struckBack, dealt.attackerUniqueIdentifier(), victim, rule))
                    .as("seed %s, %s told they may defend themselves and striking %s ms later, %s", seed, Players.nameOf(victim), delayMs, rule)
                    .isTrue();
        });
        return 1;
    }

    /** A blow both of whose sides are in the life the fight shows them in: what a telling is asked of. */
    private static boolean aBlowOfTheLivesBeingLived(FightDtoImp fight, AttackDto blow) {
        return HitLives.isRecorded(blow) && !blow.wasLethal() && blow.answeringAttacker()
                .filter(attacker -> HitLives.present(fight.attacks(), attacker).equals(blow.attackerLife()))
                .isPresent()
                && HitLives.present(fight.attacks(), blow.answeringVictim()).equals(blow.victimSideLife());
    }

    /**
     * When a told player strikes the attacker dead, in milliseconds after the telling: at that moment,
     * and a second and five seconds on, with no hit between, the attack still fresh.
     */
    private static final List<Long> AT_ONCE_AND_SOON = List.of(0L, 1_000L, 5_000L);

    /**
     * The fight with one more blow, this long after the last: the striker, in this life of theirs,
     * kills the attacker.
     */
    private static FightDtoImp struckDead(FightDtoImp fight, AttackDto opening, UUID attacker, UUID striker, int strikerLife, long delayMs) {
        WeaponAttackDto blow = WeaponAttackDto.of(TimestampDto.of(opening.timestamp().toEpochMilliUtc() + delayMs), striker, attacker,
                opening.location(), true, 20.0D, true, new byte[] {7});
        ((RecordedAttack) blow).answers(striker, opening.answeringAttacker().orElseThrow(), Lawfulness.CRIME);
        ((RecordedAttack) blow).inLives(strikerLife, opening.attackerLife().getAsInt());
        List<AttackDto> withIt = new ArrayList<>(fight.attacks());
        withIt.add(blow);
        FightDtoImp struck = new FightDtoImp(fight.fightStart(), fight.fightEnd(), withIt, PLAYERS, UUID.randomUUID());
        fight.stepInNotices().forEach(struck::addStepInNotice);
        return struck;
    }

    /** Every verdict the rules give about every death in a fight, under every rule. */
    private static List<String> deathVerdicts(FightDto fight) {
        return RULES.stream().flatMap(rule -> deathVerdicts(fight, rule).stream()).toList();
    }

    @Test
    @DisplayName("a fight whose deciding blows say nothing of lives is judged as one stored before them, whatever its other hits say")
    void livesOnTheOtherHitsOfAnUnrecordedFightChangeNothing() {
        int compared = 0;
        for (long seed = 1; seed <= 4_000; seed++) {
            Script script = Script.random(new Random(seed), true);
            if (!script.hasADeath()) {
                continue;
            }
            FightDto marked = script.fightWithDecidingBlowsUnrecorded().build();
            FightDto notRecorded = script.fight(Fights.fight()).livesNotRecorded().build();
            Assertions.assertThat(differences(verdicts(marked), verdicts(notRecorded))).as("seed %s: %s", seed, script).isEmpty();
            compared++;
        }
        Assertions.assertThat(compared).as("fights compared").isGreaterThan(3_000);
    }

    @Test
    @DisplayName("every death judged on the fight as production holds it, carried on and pruned, gives the verdicts of the whole list")
    void thePruneChangesNoVerdict() throws IOException {
        Properties size = size();
        long fights = Long.parseLong(size.getProperty("fights", "3000"));
        int longest = Integer.parseInt(size.getProperty("length", "19"));
        int judged = 0;
        for (long seed = 1; seed <= fights; seed++) {
            Script script = Script.random(new Random(seed), true, longest);
            judged += script.playedAsProductionAgreesWithTheWholeList(seed);
        }
        // About 1.8 deaths a fight over 20,000 fights, more over the first 3,000: two a fight failed a
        // larger run by hand with every verdict agreeing.
        Assertions.assertThat(judged).as("deaths judged").isGreaterThan((int) Math.min(Integer.MAX_VALUE, fights * 3 / 2));
    }

    /**
     * How many fights fence iii plays, and how long the longest is: 3,000 of up to nineteen steps in
     * the build. A file {@code build/fence-iii.properties} with {@code fights} and {@code length} plays
     * it larger, once, by hand.
     */
    private static Properties size() throws IOException {
        Properties size = new Properties();
        Path file = Path.of("build", "fence-iii.properties");
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                size.load(reader);
            }
        }
        return size;
    }

    /** The lines on which two lists of verdicts differ, each with the rule it was asked under. */
    private static List<String> differences(List<String> actual, List<String> expected) {
        Assertions.assertThat(actual).hasSameSizeAs(expected);
        int perRule = actual.size() / Math.max(1, RULES.size());
        return IntStream.range(0, actual.size())
                .filter(line -> !actual.get(line).equals(expected.get(line)))
                .mapToObj(line -> actual.get(line) + " | expected " + expected.get(line)
                        + " | rule " + (perRule == 0 ? "?" : String.valueOf(RULES.get(Math.min(RULES.size() - 1, line / perRule)))))
                .toList();
    }

    /** Every verdict the rules give about every death in a fight, and who may step in at its last hit. */
    private static List<String> verdicts(FightDto fight) {
        List<String> lines = new ArrayList<>();
        RULES.forEach(rule -> lines.addAll(deathVerdicts(fight, rule)));
        RULES.forEach(rule -> lines.addAll(stepInVerdicts(fight, rule)));
        return lines;
    }

    private static List<String> deathVerdicts(FightDto fight, AttributionRule rule) {
        return DECEASED.stream().flatMap(deceased -> Stream.concat(
                Stream.of("self-defence " + Players.nameOf(deceased) + " " + SelfDefenceResolver.isSelfDefence(fight, deceased, rule)),
                PLAYERS.stream().filter(player -> !player.equals(deceased)).map(player -> "defending " + Players.nameOf(deceased)
                        + " " + Players.nameOf(player) + " " + SelfDefenceResolver.wasDefending(fight, deceased, player, rule))))
                .toList();
    }

    /**
     * Who may step in at the last hit. Asked only where that hit killed nobody: a bystander is told as
     * the opening blow is recorded, before a death marks any blow as the one that killed.
     */
    private static List<String> stepInVerdicts(FightDto fight, AttributionRule rule) {
        if (fight.attacks().isEmpty() || List.copyOf(fight.attacks()).getLast().wasLethal()) {
            return List.of();
        }
        UUID victim = List.copyOf(fight.attacks()).getLast().answeringVictim();
        return attackersOfTheLastHit(fight).flatMap(attacker -> PLAYERS.stream().filter(bystander -> !bystander.equals(attacker))
                .map(bystander -> "may step in " + Players.nameOf(attacker) + " " + Players.nameOf(bystander) + " "
                        + SelfDefenceResolver.mayStepIn(fight, attacker, victim, bystander, rule)))
                .toList();
    }

    /** Who a bystander would step in against at the last hit: whoever answers for it, and whoever dealt it. */
    private static Stream<UUID> attackersOfTheLastHit(FightDto fight) {
        AttackDto last = List.copyOf(fight.attacks()).getLast();
        Set<UUID> attackers = new HashSet<>();
        last.answeringAttacker().ifPresent(attackers::add);
        if (last instanceof AttackerAttackDto dealt) {
            attackers.add(dealt.attackerUniqueIdentifier());
        }
        return attackers.stream().sorted();
    }

    /** What the rules say about one death: self-defence, who was defending, who is named, and the kill credit. */
    private static List<String> aboutTheDeath(FightDto fight, UUID deceased) {
        String name = Players.nameOf(deceased);
        List<String> lines = new ArrayList<>(RULES.stream().flatMap(rule -> deathVerdicts(fight, rule).stream()
                .filter(line -> line.startsWith("self-defence " + name + " ") || line.startsWith("defending " + name + " ")))
                .toList());
        RULES.forEach(rule -> lines.add("named " + CaseAttribution.resolvePerpetratorIds(fight, deceased, rule).stream()
                .map(Players::nameOf).sorted().toList()));
        RULES.forEach(rule -> lines.add("credit " + KillCredit.read(fight, deceased, rule)
                .map(credit -> credit.killers().stream().map(Players::nameOf).sorted().toList() + " "
                        + credit.killer().map(Players::nameOf)).orElse("none")));
        return lines;
    }

    /**
     * A random fight as steps, generated so that it could happen: nobody dead strikes or is struck,
     * a dead player's harm is of a life they have lived, a pet bites for a dead owner and is struck
     * while its owner is dead, and a pet killed acts no more.
     */
    private record Script(List<Step> steps) {

        static Script random(Random random, boolean deathsOnTheWay) {
            return random(random, deathsOnTheWay, 19);
        }

        static Script random(Random random, boolean deathsOnTheWay, int longest) {
            World world = new World();
            List<Step> steps = new ArrayList<>();
            int length = 4 + random.nextInt(longest - 3);
            IntStream.range(0, length).forEach(step -> {
                world.next(random, deathsOnTheWay).map(world::took).ifPresent(steps::add);
                if (deathsOnTheWay && random.nextInt(8) == 0) {
                    steps.addAll(world.toldThenDies(random));
                }
            });
            if (!deathsOnTheWay) {
                world.aKilling(random).map(world::took).ifPresent(steps::add);
            }
            return new Script(List.copyOf(steps));
        }

        boolean hasADeath() {
            return steps.stream().anyMatch(Step::lethal);
        }

        Fights fight(Fights fight) {
            steps.forEach(step -> step.apply(fight));
            return fight;
        }

        /** The same fight, its deaths and its last hit saying nothing of lives. */
        Fights fightWithDecidingBlowsUnrecorded() {
            Fights fight = Fights.fight();
            int lastHit = IntStream.range(0, steps.size()).filter(index -> steps.get(index).isAHit()).max().orElse(-1);
            IntStream.range(0, steps.size()).forEach(index -> {
                Step step = steps.get(index);
                step.apply(fight);
                if (step.isAHit() && (step.lethal() || index == lastHit)) {
                    fight.notRecorded();
                }
            });
            return fight;
        }

        /**
         * Plays the fight as production does - each hit added, each notice kept, and at each death
         * the fight carried on without what no rule reads - and judges each death on that and on the
         * whole list of hits since the fight began, with every notice told since. A
         * death that carries nothing on ends the fight, and the next hit starts another, as it does in
         * production. Returns how many deaths were judged.
         */
        int playedAsProductionAgreesWithTheWholeList(long seed) {
            FightDto built = fight(Fights.fight()).build();
            List<AttackDto> hits = List.copyOf(built.attacks());
            List<StepInNotice> notices = List.copyOf(built.stepInNotices());
            Played played = new Played(seed, this);
            int[] next = {0, 0};
            steps.forEach(step -> {
                if (step.isANotice()) {
                    played.told(notices.get(next[1]++));
                } else if (step.isAHit()) {
                    played.hit(hits.get(next[0]++));
                } else if (step.kind().equals("died unseen")) {
                    played.diedUnseen(step.by());
                }
            });
            return played.judged;
        }

        @Override
        public String toString() {
            return steps.stream().map(Step::toString).toList().toString();
        }
    }

    /** A fight being played: the live fight as production holds it, and the whole list beside it. */
    private static final class Played {

        private final long seed;
        private final Script script;
        private FightDtoImp live = fresh(List.of());
        private final List<AttackDto> whole = new ArrayList<>();
        private final List<StepInNotice> wholeNotices = new ArrayList<>();
        /** How many times each player has died, as the recorder counts it. */
        private final Map<UUID, Integer> lives = new HashMap<>();
        /** Each death the live fight was told of, and where among the whole list's hits, for the whole fight to be told too. */
        private final List<Ended> ends = new ArrayList<>();
        private int judged;

        /** A death told to a fight: who, the life it ended, when, and how many of the whole list's hits came before it. */
        private record Ended(UUID player, int life, long at, int after) {
        }

        /** The fight is told of a death of a player, as the recorder tells every fight they are in. */
        private void died(UUID player, long at) {
            int life = lives.merge(player, 1, Integer::sum) - 1;
            live.lifeEnded(player, life, at);
            ends.add(new Ended(player, life, at, whole.size()));
        }

        /** A death the fight holds no blow for: told all the same, at the moment of the last hit. */
        void diedUnseen(UUID player) {
            died(player, whole.isEmpty() ? 1_735_689_600_000L : whole.getLast().timestamp().toEpochMilliUtc());
        }

        private final Random carryPath;

        Played(long seed, Script script) {
            this.seed = seed;
            this.script = script;
            this.carryPath = new Random(seed);
        }

        void told(StepInNotice notice) {
            live.addStepInNotice(notice);
            wholeNotices.add(notice);
        }

        void hit(AttackDto hit) {
            live.addAttack(hit);
            whole.add(hit);
            boolean aPlayerDied = hit.wasLethal() && hit.wasHit() && PLAYERS.contains(hit.victimUniqueIdentifier())
                    && hit.victimUniqueIdentifier().equals(hit.answeringVictim());
            if (aPlayerDied) {
                died(hit.victimUniqueIdentifier(), hit.timestamp().toEpochMilliUtc());
            }
            FightDtoImp all = wholeFight();
            Assertions.assertThat(differences(RULES.stream().flatMap(rule -> tellings(live, rule).stream()).toList(),
                            RULES.stream().flatMap(rule -> tellings(all, rule).stream()).toList()))
                    .as("seed %s, who is told at hit %s: %s", seed, whole.size(), script)
                    .isEmpty();
            if (!hit.wasLethal() || !hit.wasHit()) {
                return;
            }
            UUID deceased = hit.victimUniqueIdentifier();
            Assertions.assertThat(differences(aboutTheDeath(live, deceased), aboutTheDeath(all, deceased)))
                    .as("seed %s, the death of %s at hit %s: %s", seed, Players.nameOf(deceased), whole.size(), script)
                    .isEmpty();
            judged++;
            // Either way production carries a fight on after a death: a case taken, or none opened.
            if (carryPath.nextBoolean()) {
                live = live.goneOnAfterADeathThatOpensNoCase(deceased);
                return;
            }
            Optional<FightDtoImp> carried = live.carriedOnAfter(deceased, true);
            if (carried.isPresent()) {
                live = carried.get();
            } else {
                live = fresh(List.of());
                whole.clear();
                wholeNotices.clear();
                ends.clear();
                // The fight that goes on is a new one, told of the lives each player is in, as routing
                // tells the fight a hit lands in.
                lives.forEach((player, life) -> {
                    if (life > 0) {
                        live.lifeEnded(player, life - 1, 1_735_689_600_000L);
                        ends.add(new Ended(player, life - 1, 1_735_689_600_000L, 0));
                    }
                });
            }
        }

        /** The whole list of hits as one fight, told of every death where the live one was. */
        private FightDtoImp wholeFight() {
            FightDtoImp all = fresh(List.of());
            IntStream.rangeClosed(0, whole.size()).forEach(index -> {
                ends.stream().filter(end -> end.after() == index).forEach(end -> all.lifeEnded(end.player(), end.life(), end.at()));
                if (index < whole.size()) {
                    all.addAttack(whole.get(index));
                }
            });
            wholeNotices.forEach(all::addStepInNotice);
            return all;
        }

        /**
         * Who is told what at the last hit, as the notifications ask it: each bystander in the life
         * they are in, and the player struck.
         */
        private List<String> tellings(FightDtoImp fight, AttributionRule rule) {
            if (fight.attacks().isEmpty() || List.copyOf(fight.attacks()).getLast().wasLethal()) {
                return List.of();
            }
            UUID victim = List.copyOf(fight.attacks()).getLast().answeringVictim();
            return attackersOfTheLastHit(fight).flatMap(attacker -> Stream.concat(
                    Stream.of("may defend themselves " + Players.nameOf(attacker) + " " + SelfDefenceResolver.mayDefendThemselves(fight, attacker, rule)),
                    PLAYERS.stream().filter(bystander -> !bystander.equals(attacker)).map(bystander -> "may step in " + Players.nameOf(attacker)
                            + " " + Players.nameOf(bystander) + " " + SelfDefenceResolver.mayStepIn(fight, attacker, victim, bystander,
                            lives.getOrDefault(bystander, 0), rule))))
                    .toList();
        }

        private static FightDtoImp fresh(List<AttackDto> hits) {
            return new FightDtoImp(TimestampDto.of(1_735_689_600_000L), TimestampDto.of(1_735_689_600_000L), hits, PLAYERS,
                    UUID.randomUUID());
        }
    }

    /** One step of a script, applied to the fixture. */
    private record Step(String kind, UUID by, UUID on, UUID third, int behind, boolean ownerDead, int seconds) {

        boolean lethal() {
            return kind.endsWith("kill") || kind.equals("pet killed");
        }

        boolean isAHit() {
            return !kind.equals("pause") && !kind.equals("told") && !kind.equals("back") && !kind.equals("died unseen");
        }

        boolean isANotice() {
            return kind.equals("told");
        }

        void apply(Fights fight) {
            switch (kind) {
                case "melee" -> fight.melee(by, on);
                case "miss" -> fight.miss(by, on);
                case "kill" -> fight.kill(by, on);
                case "lawful duel" -> fight.lawfulAttackFor(by, on, 1.0D, Lawfulness.DUEL);
                case "lawful consent" -> fight.lawfulAttackFor(by, on, 1.0D, Lawfulness.CONSENT);
                case "lawful place" -> fight.lawfulAttackFor(by, on, 1.0D, Lawfulness.PLACE);
                case "fire" -> fight.hazard(by, on, Hazard.FIRE, 1.0D);
                case "fire kill" -> fight.hazardKill(by, on, Hazard.FIRE, 1.0D);
                case "blast" -> fight.blastFor(by, on, 2.0D);
                case "blast kill" -> fight.blastKillFor(by, on, 2.0D);
                case "thorns" -> fight.thornsFor(by, on, 1.0D);
                case "shot" -> fight.shot(by, on);
                case "shot kill" -> fight.shotKill(by, on);
                case "bite" -> fight.petBite(third, by, on, 2.0D);
                case "lawful bite duel" -> fight.lawfulPetBiteFor(third, by, on, 2.0D, Lawfulness.DUEL);
                case "lawful bite consent" -> fight.lawfulPetBiteFor(third, by, on, 2.0D, Lawfulness.CONSENT);
                case "lawful bite place" -> fight.lawfulPetBiteFor(third, by, on, 2.0D, Lawfulness.PLACE);
                case "bite kill" -> fight.petKill(third, by, on, 2.0D);
                case "hit pet" -> fight.hitOnPet(by, third, on);
                case "pet killed" -> fight.petKilled(by, third, on);
                case "creature" -> fight.mobHitFor(on, "ZOMBIE", 2.0D);
                case "creature kill" -> fight.mobKillFor(on, "ZOMBIE", 2.0D);
                case "pause" -> fight.pause(seconds);
                case "told" -> fight.told(by, on, third);
                case "died unseen" -> fight.diedUnseen(by);
                default -> {
                    // "back": somebody dead comes back, which writes nothing
                }
            }
            if (behind > 0) {
                fight.leftBehind(behind);
            }
            if (ownerDead) {
                fight.whileItsOwnerIsDead();
            }
        }

        @Override
        public String toString() {
            String who = by == null ? "" : Players.nameOf(by);
            String whom = on == null ? "" : ">" + Players.nameOf(on);
            return kind + " " + who + whom + (behind > 0 ? " behind " + behind : "") + (ownerDead ? " owner dead" : "")
                    + (seconds > 0 ? " " + seconds + "s" : "");
        }
    }

    /** Harm somebody can leave behind when they die: the last is no killing blow of its own. */
    private static final List<String> HARM = List.of("fire", "shot", "blast", "thorns");

    /** Lulls long enough to pass the recorder's horizon, and twice it: half an hour to three hours, in seconds. */
    private static final List<Long> HOURS = List.of(1_800L, 3_600L, 3_660L, 5_400L, 7_260L, 10_800L);

    /** The recorder's horizon, in seconds. */
    private static final long HORIZON_SECONDS = 3_600L;

    private static List<UUID> petsOf(UUID owner) {
        return owner.equals(A) ? List.of(WOLF_A, WOLF_A2) : owner.equals(B) ? List.of(WOLF_B) : List.of();
    }

    /** Who is dead, how often each has died, and which pets live: what keeps a script possible. */
    private static final class World {

        private final Set<UUID> dead = new HashSet<>();
        private final Map<UUID, Integer> deaths = new HashMap<>();
        private final Set<UUID> petsAlive = new HashSet<>(List.of(WOLF_A, WOLF_A2, WOLF_B));
        private final Map<UUID, List<Long>> deathTimes = new HashMap<>();
        private long now;

        /** The clock moves on by the step: a second for each hit, as the fixture's, and a pause by its length. */
        Step took(Step step) {
            if (step.isAHit()) {
                now++;
            } else if (step.kind().equals("pause")) {
                now += step.seconds();
            }
            return step;
        }

        /** How many of the player's latest deaths are within the horizon: how many deaths back harm of theirs can be of. */
        private int deathsWithinTheHorizon(UUID player) {
            List<Long> times = deathTimes.getOrDefault(player, List.of());
            return (int) IntStream.range(0, times.size()).map(back -> times.size() - 1 - back)
                    .takeWhile(index -> now - times.get(index) <= HORIZON_SECONDS).count();
        }

        /** A pet of the owner's that is alive, if they have one. */
        private Optional<UUID> livingPetOf(Random random, UUID owner) {
            List<UUID> living = petsOf(owner).stream().filter(petsAlive::contains).toList();
            return living.isEmpty() ? Optional.empty() : Optional.of(living.get(random.nextInt(living.size())));
        }

        Optional<Step> next(Random random, boolean deathsOnTheWay) {
            UUID by = PLAYERS.get(random.nextInt(PLAYERS.size()));
            UUID on = PLAYERS.get(random.nextInt(PLAYERS.size()));
            UUID owner = random.nextBoolean() ? A : B;
            int roll = random.nextInt(deathsOnTheWay ? 22 : 15);
            if (roll == 0) {
                int length = random.nextInt(12);
                long seconds = length == 0 ? HOURS.get(random.nextInt(HOURS.size())) : length <= 3 ? 20 + random.nextInt(40) : 1 + random.nextInt(6);
                return Optional.of(new Step("pause", null, null, null, 0, false, (int) seconds));
            }
            if (roll == 1) {
                UUID third = PLAYERS.get(random.nextInt(PLAYERS.size()));
                return by.equals(on) || third.equals(by) || third.equals(on) ? Optional.empty()
                        : Optional.of(new Step("told", by, on, third, 0, false, 0));
            }
            if (roll == 2 && !dead.isEmpty()) {
                UUID back = dead.iterator().next();
                dead.remove(back);
                return Optional.of(new Step("back", back, null, null, 0, false, 0));
            }
            if (roll <= 4) {
                return bite(random, owner, on, false, roll == 4 && random.nextBoolean());
            }
            if (roll <= 6) {
                return blowOnAPet(random, by, owner, false);
            }
            if (roll == 7) {
                return dead.contains(on) ? Optional.empty() : Optional.of(new Step("creature", null, on, null, 0, false, 0));
            }
            if (roll <= 9) {
                return harm(random, by, on, HARM.get(random.nextInt(HARM.size())), false);
            }
            if (roll <= 14) {
                return blowBetweenTheLiving(by, on, roll == 13 ? "miss" : roll == 14 ? "lawful " + why(random) : "melee");
            }
            return aDeath(random, by, on, owner, roll);
        }

        /**
         * A bystander told of an attack who dies before acting, and whose harm of that life - an arrow
         * loosed, lit TNT, their wolf biting on while they are dead - lands on the attacker afterwards,
         * killing them or not. Nothing of the bystander's ended life is on record when they die.
         */
        List<Step> toldThenDies(Random random) {
            UUID attacker = PLAYERS.get(random.nextInt(PLAYERS.size()));
            UUID defended = PLAYERS.get(random.nextInt(PLAYERS.size()));
            UUID bystander = PLAYERS.get(random.nextInt(PLAYERS.size()));
            if (attacker.equals(defended) || bystander.equals(attacker) || bystander.equals(defended)
                    || dead.contains(attacker) || dead.contains(defended) || dead.contains(bystander)) {
                return List.of();
            }
            List<Step> steps = new ArrayList<>(List.of(
                    took(new Step("melee", attacker, defended, null, 0, false, 0)),
                    took(new Step("told", attacker, defended, bystander, 0, false, 0))));
            killed(bystander, new Step("creature kill", null, bystander, null, 0, false, 0)).map(this::took).ifPresent(steps::add);
            boolean kills = random.nextBoolean();
            boolean hasAPet = livingPetOf(random, bystander).isPresent();
            Optional<Step> leftBehind = hasAPet && random.nextBoolean()
                    ? bite(random, bystander, attacker, kills, false)
                    : harm(random, bystander, attacker, random.nextBoolean() ? "shot" : "blast", kills);
            leftBehind.map(this::took).ifPresent(steps::add);
            return steps;
        }

        /** The killing a fight with no earlier death ends in. */
        Optional<Step> aKilling(Random random) {
            UUID by = PLAYERS.get(random.nextInt(PLAYERS.size()));
            UUID on = PLAYERS.get(random.nextInt(PLAYERS.size()));
            UUID owner = random.nextBoolean() ? A : B;
            return switch (random.nextInt(4)) {
                case 0 -> bite(random, owner, on, true, false);
                case 1 -> harm(random, by, on, "fire", true);
                case 2 -> blowOnAPet(random, by, owner, true);
                default -> blowBetweenTheLiving(by, on, "kill");
            };
        }

        private Optional<Step> aDeath(Random random, UUID by, UUID on, UUID owner, int roll) {
            return switch (roll) {
                case 15 -> blowBetweenTheLiving(by, on, "kill");
                case 16 -> harm(random, by, on, HARM.get(random.nextInt(HARM.size() - 1)), true);
                case 17 -> bite(random, owner, on, true, false);
                case 18 -> blowOnAPet(random, by, owner, true);
                case 19 -> dead.contains(on) ? Optional.empty() : killed(on, new Step("creature kill", null, on, null, 0, false, 0));
                case 20 -> {
                    if (dead.contains(by)) {
                        yield Optional.empty();
                    }
                    deaths.merge(by, 1, Integer::sum);
                    deathTimes.computeIfAbsent(by, _ -> new ArrayList<>()).add(now);
                    dead.add(by);
                    yield Optional.of(new Step("died unseen", by, null, null, 0, false, 0));
                }
                default -> blowBetweenTheLiving(by, on, "kill");
            };
        }

        private Optional<Step> blowBetweenTheLiving(UUID by, UUID on, String kind) {
            if (by.equals(on) || dead.contains(by) || dead.contains(on)) {
                return Optional.empty();
            }
            Step step = new Step(kind, by, on, null, 0, false, 0);
            return kind.equals("kill") ? killed(on, step) : Optional.of(step);
        }

        /**
         * Fire or a shot: of the life being lived, or, for somebody who has died, of one they lived and
         * ended within the horizon, up to as many deaths back as they died within it.
         */
        private Optional<Step> harm(Random random, UUID by, UUID on, String kind, boolean kills) {
            int back = deathsWithinTheHorizon(by);
            if (by.equals(on) || dead.contains(on) || dead.contains(by) && back == 0) {
                return Optional.empty();
            }
            int behind = dead.contains(by) ? 1 + random.nextInt(back) : back > 0 && random.nextInt(3) == 0 ? 1 + random.nextInt(back) : 0;
            Step step = new Step(kills ? kind + " kill" : kind, by, on, null, behind, false, 0);
            return kills ? killed(on, step) : Optional.of(step);
        }

        /**
         * A pet's bite: for the life that just ended while its owner is dead, within the horizon of that
         * death, and past it for the life they will come back to. A lawful one starts nothing.
         */
        private Optional<Step> bite(Random random, UUID owner, UUID on, boolean kills, boolean lawful) {
            // Drawn before anything else, so a bite that is not written still leaves the draws after it as they were.
            String why = lawful ? why(random) : "";
            Optional<UUID> pet = livingPetOf(random, owner);
            if (owner.equals(on) || dead.contains(on) || pet.isEmpty()) {
                return Optional.empty();
            }
            int behind = dead.contains(owner) && deathsWithinTheHorizon(owner) > 0 ? 1 : 0;
            String kind = kills ? "bite kill" : lawful ? "lawful bite " + why : "bite";
            Step step = new Step(kind, owner, on, pet.get(), behind, false, 0);
            return kills ? killed(on, step) : Optional.of(step);
        }

        /**
         * Why a lawful hit was no crime, as a live fight records it: a duel, consent or the place. Never
         * unknown, which only rows stored before the reason hold: a prune that let go of one direction
         * of a pair would read it as consent where the whole fight reads a duel, which no real fight does.
         */
        private static String why(Random random) {
            return List.of("duel", "consent", "place").get(random.nextInt(3));
        }

        /** A blow on a pet: on the life that just ended while its owner is dead, within the horizon of that death. */
        private Optional<Step> blowOnAPet(Random random, UUID by, UUID owner, boolean kills) {
            Optional<UUID> pet = livingPetOf(random, owner);
            if (by.equals(owner) || dead.contains(by) || pet.isEmpty()) {
                return Optional.empty();
            }
            if (kills) {
                petsAlive.remove(pet.get());
            }
            boolean ownerDead = dead.contains(owner) && deathsWithinTheHorizon(owner) > 0;
            return Optional.of(new Step(kills ? "pet killed" : "hit pet", by, owner, pet.get(), 0, ownerDead, 0));
        }

        private Optional<Step> killed(UUID on, Step step) {
            dead.add(on);
            deaths.merge(on, 1, Integer::sum);
            deathTimes.computeIfAbsent(on, _ -> new ArrayList<>()).add(now);
            return Optional.of(step);
        }
    }
}
