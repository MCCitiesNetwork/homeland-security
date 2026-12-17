package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

/**
 * What a fight that never ends costs to hold. A brawl of ten players goes on for hours, and each of
 * them dies about once a minute: a fight production carries on through every one of those deaths.
 * <p>
 * The bound is the rule for hits stored before lives were kept, run over the same brawl. That rule
 * keeps a hit while somebody on either end of it has not died since, so it holds about the hits of
 * the lives being lived. The rule for hits recorded with lives keeps those too, and as well the hits
 * between a defender's life and the defended's that a kept notice names, the blow that ended a life
 * a judgement reads, and a pet's fight that may yet carry its owner on. None of that grows with the
 * length of the fight, so the one is held to a few times the other, however long the brawl goes on,
 * with wolves that never die and a player who never dies as well; and a brawl of three hours holds
 * under a tenth of its hits, so the rule it is held to cannot grow with the fight unseen either.
 * <p>
 * What a prune costs is counted, not timed ({@link CountedHit}): every read of what a rule judges a
 * hit by. A busy machine cannot fail it, and a prune that read every hit again for each hit would.
 */
class FightPruneCostTest {

    private static final long START = 1_735_689_600_000L;
    private static final LocationDto HERE = LocationDto.of(Players.OVERWORLD, 0.5D, 64.0D, 0.5D);
    private static final List<UUID> PLAYERS = IntStream.range(0, 10).mapToObj(index -> Players.named("brawler-" + index)).toList();
    private static final List<UUID> WOLVES = IntStream.range(0, 10).mapToObj(index -> Players.named("wolf-of-brawler-" + index)).toList();

    @Test
    @DisplayName("a brawl of three hours holds no more hits than a few times what the rule before lives holds")
    void aLongBrawlHoldsAFewLivesOfHits() {
        Brawl recorded = Brawl.play(1, 3 * 3_600, true, Shape.PLAIN);
        Brawl unrecorded = Brawl.play(1, 3 * 3_600, false, Shape.PLAIN);
        pruned(recorded, unrecorded);

        Assertions.assertThat(recorded.mostKept).as("hits held at most, a hit a second").isLessThanOrEqualTo(3 * unrecorded.mostKept);
        Assertions.assertThat(recorded.mostKept).as("hits held at most, of the 10,800 dealt").isLessThan(10_800 / 10);
    }

    @Test
    @DisplayName("a brawl of ten hits a second holds no more hits than a few times what the rule before lives holds")
    void aBusyBrawlHoldsAFewLivesOfHits() {
        Brawl recorded = Brawl.play(10, 1_800, true, Shape.PLAIN);
        Brawl unrecorded = Brawl.play(10, 1_800, false, Shape.PLAIN);
        pruned(recorded, unrecorded);

        Assertions.assertThat(recorded.mostKept).as("hits held at most, ten hits a second")
                .isLessThanOrEqualTo(3 * unrecorded.mostKept);
    }

    /**
     * Two bystanders told at every first blow. A notice is kept only while a death of the attacker's
     * life it names can still be judged, so the fight holds no more of them than were told of the
     * lives its attackers are in now, or have just left; and the hits a notice keeps are no more than
     * a few times what the rule before lives holds.
     */
    @Test
    @DisplayName("a brawl told of again and again holds the notices of the lives being lived, not every telling of the last hours")
    void aToldBrawlHoldsTheNoticesOfTheLivesBeingLived() {
        Brawl recorded = Brawl.play(1, 3 * 3_600, true, Shape.TOLD);
        Brawl unrecorded = Brawl.play(1, 3 * 3_600, false, Shape.TOLD);
        pruned(recorded, unrecorded);

        Assertions.assertThat(recorded.told).as("tellings").isGreaterThan(5_000);
        Assertions.assertThat(recorded.mostNoticesOverTheirLives).as("notices held beyond those of the lives being lived").isLessThanOrEqualTo(0);
        Assertions.assertThat(recorded.mostKept).as("hits held at most").isLessThanOrEqualTo(3 * unrecorded.mostKept);
    }

    @Test
    @DisplayName("a brawl of wolves that never die, and of a player who never dies, holds no more hits than a few times the rule before lives")
    void petsAndAPlayerWhoNeverDiesHoldAFewTimesTheRuleBeforeLives() {
        Shape.PETS_AND_ONE_WHO_NEVER_DIES.forEach(shape -> {
            Brawl recorded = Brawl.play(1, 3_600, true, shape);
            Brawl unrecorded = Brawl.play(1, 3_600, false, shape);
            pruned(recorded, unrecorded);
            Assertions.assertThat(recorded.mostKept).as("hits held at most, %s", shape).isLessThanOrEqualTo(3 * unrecorded.mostKept);
        });
    }

    /**
     * Wolves that never die and two bystanders told at every first blow: the shape that made the prune
     * slow, a walk of every carry for each one kept and a group of lives built afresh for each notice.
     * An hour of it reads no more in a prune than ten times what a plain brawl of half an hour does.
     */
    @Test
    @DisplayName("a brawl of wolves told of again and again prunes within a few times what a plain brawl does")
    void wolvesAndNoticesPruneWithinAFewTimesAPlainBrawl() {
        long plain = Brawl.play(4, 1_800, true, Shape.PLAIN).averagePruneReads();
        long told = Brawl.play(2, 3_600, true, Shape.PETS_TOLD).averagePruneReads();
        Assertions.assertThat(plain).as("reads a prune of the plain brawl").isPositive();

        Assertions.assertThat(told).as("reads a prune, against the plain brawl's %s", plain).isLessThan(10 * plain);
    }

    /**
     * That each brawl was pruned and held hits, so a bound of a few times the other cannot pass with
     * both at nothing: a death every six seconds is a prune every six seconds.
     */
    private static void pruned(Brawl recorded, Brawl unrecorded) {
        Assertions.assertThat(recorded.prunes).as("prunes of the brawl recorded with lives").isPositive();
        Assertions.assertThat(unrecorded.prunes).as("prunes of the brawl recorded before lives").isPositive();
        Assertions.assertThat(recorded.mostKept).as("hits held at most, recorded with lives").isPositive();
        Assertions.assertThat(unrecorded.mostKept).as("hits held at most, recorded before lives").isPositive();
    }

    /** What the brawl is made of besides blows between players. */
    private enum Shape {
        PLAIN,
        /** Two bystanders told at every first blow between two lives. */
        TOLD,
        /** Every player has a wolf that never dies, and two hits in five are bites or blows on a wolf. */
        PETS,
        /** The first player never dies, and is on half the hits. */
        ONE_WHO_NEVER_DIES,
        /** Wolves, as {@link #PETS}, and two bystanders told at every first blow, as {@link #TOLD}. */
        PETS_TOLD;

        static final List<Shape> PETS_AND_ONE_WHO_NEVER_DIES = List.of(PETS, ONE_WHO_NEVER_DIES);
    }

    /**
     * A prune costs about the number of hits: the same prune of a fight ten times the size reads
     * no more than about twenty-five times as much. The prune that read every hit again for each hit
     * read about a hundred times as much.
     */
    @Test
    @DisplayName("going on after a death in a fight ten times the size costs about ten times as much, not a hundred")
    void aPruneCostsAboutTheNumberOfHits() {
        AtomicLong smallReads = new AtomicLong();
        AtomicLong largeReads = new AtomicLong();
        FightDtoImp small = withHits(smallReads, 800);
        FightDtoImp large = withHits(largeReads, 8_000);
        UUID deceased = PLAYERS.getFirst();
        smallReads.set(0);
        largeReads.set(0);

        small.goneOnAfterADeathThatOpensNoCase(deceased);
        large.goneOnAfterADeathThatOpensNoCase(deceased);

        Assertions.assertThat(largeReads.get()).as("reads for eight thousand hits, against %s for eight hundred", smallReads.get())
                .isLessThan(25L * smallReads.get());
    }

    private static FightDtoImp withHits(AtomicLong reads, int hits) {
        FightDtoImp fight = FightDtoImp.start(TimestampDto.of(START), UUID.randomUUID());
        Random random = new Random(7);
        IntStream.range(0, hits).forEach(index -> fight.addAttack(Brawl.hit(reads, random, index / 10, false, true, new int[PLAYERS.size()])));
        return fight;
    }

    /** Ten players hitting each other at random, a death every six seconds, carried on as production does. */
    private static final class Brawl {

        private final boolean recorded;
        private final Shape shape;
        private final Random random = new Random(5);
        private final AtomicLong reads = new AtomicLong();
        private final int[] lives = new int[PLAYERS.size()];
        private final List<StepInNotice> tellings = new ArrayList<>();
        private FightDtoImp fight = FightDtoImp.start(TimestampDto.of(START), UUID.randomUUID());
        private int mostKept;
        private long pruning;
        private int prunes;
        private int mostNoticesOverTheirLives = Integer.MIN_VALUE;
        private int told;

        private Brawl(boolean recorded, Shape shape) {
            this.recorded = recorded;
            this.shape = shape;
        }

        long averagePruneReads() {
            return prunes == 0 ? 0L : pruning / prunes;
        }

        static Brawl play(int hitsASecond, long seconds, boolean recorded, Shape shape) {
            Brawl brawl = new Brawl(recorded, shape);
            for (long second = 0; second < seconds; second++) {
                brawl.second(second, hitsASecond);
            }
            return brawl;
        }

        private void second(long second, int hitsASecond) {
            IntStream.range(0, hitsASecond).forEach(count -> {
                boolean kills = count == 0 && second % 6 == 0;
                AttackDto hit = shaped(second, kills);
                boolean first = hit.answeringAttacker().filter(attacker -> !fight.hasExchanged(attacker, hit.answeringVictim())).isPresent();
                fight.addAttack(hit);
                if ((shape == Shape.TOLD || shape == Shape.PETS_TOLD) && first && !kills) {
                    tell(hit);
                }
                if (kills) {
                    lives[PLAYERS.indexOf(hit.victimUniqueIdentifier())]++;
                    long before = reads.get();
                    fight = fight.goneOnAfterADeathThatOpensNoCase(hit.victimUniqueIdentifier());
                    pruning += reads.get() - before;
                    prunes++;
                    mostKept = Math.max(mostKept, fight.attacks().size());
                    mostNoticesOverTheirLives = Math.max(mostNoticesOverTheirLives, fight.stepInNotices().size() - toldOfTheLivesBeingLived());
                }
            });
        }

        /** Two bystanders, told in the lives they are in, as the notifications tell them. */
        private void tell(AttackDto opening) {
            UUID attacker = opening.answeringAttacker().orElseThrow();
            IntStream.range(0, 2).forEach(each -> {
                UUID bystander = PLAYERS.get(random.nextInt(PLAYERS.size()));
                if (!bystander.equals(attacker) && !bystander.equals(opening.answeringVictim())) {
                    StepInNotice notice = new StepInNotice(attacker, opening.answeringVictim(), bystander, opening.timestamp().toEpochMilliUtc(),
                            Optional.of(new StepInNotice.Lives(lives[PLAYERS.indexOf(attacker)], lives[PLAYERS.indexOf(opening.answeringVictim())],
                                    lives[PLAYERS.indexOf(bystander)])));
                    fight.addStepInNotice(notice);
                    tellings.add(notice);
                    told++;
                }
            });
        }

        /** Every telling of an attacker's life they are in now, or have just left. */
        private int toldOfTheLivesBeingLived() {
            return (int) tellings.stream().filter(notice -> notice.lives().orElseThrow().attackerLife()
                    >= lives[PLAYERS.indexOf(notice.attacker())] - 1).count();
        }

        private AttackDto shaped(long second, boolean kills) {
            int attacker = random.nextInt(PLAYERS.size());
            int victim = (attacker + 1 + random.nextInt(PLAYERS.size() - 1)) % PLAYERS.size();
            if (shape == Shape.ONE_WHO_NEVER_DIES && random.nextBoolean()) {
                int other = 1 + random.nextInt(PLAYERS.size() - 1);
                boolean onHim = kills || random.nextBoolean();
                attacker = onHim ? 0 : other;
                victim = onHim ? other : 0;
            }
            if (kills && shape == Shape.ONE_WHO_NEVER_DIES && victim == 0) {
                victim = attacker == 1 ? 2 : 1;
            }
            int kind = (shape == Shape.PETS || shape == Shape.PETS_TOLD) && !kills ? random.nextInt(5) : 0;
            UUID by = kind == 3 ? WOLVES.get(attacker) : PLAYERS.get(attacker);
            UUID on = kind == 4 ? WOLVES.get(victim) : PLAYERS.get(victim);
            AttackDto hit = new CountedHit(reads, TimestampDto.of(START + second * 1_000L), by, on, HERE, kills);
            ((RecordedAttack) hit).answers(PLAYERS.get(attacker), PLAYERS.get(victim), Lawfulness.CRIME);
            if (recorded) {
                ((RecordedAttack) hit).inLives(lives[attacker], lives[victim]);
            }
            return hit;
        }

        static AttackDto hit(AtomicLong reads, Random random, long second, boolean kills, boolean recorded, int[] lives) {
            int attacker = random.nextInt(PLAYERS.size());
            int victim = (attacker + 1 + random.nextInt(PLAYERS.size() - 1)) % PLAYERS.size();
            AttackDto hit = new CountedHit(reads, TimestampDto.of(START + second * 1_000L), PLAYERS.get(attacker), PLAYERS.get(victim), HERE,
                    kills);
            ((RecordedAttack) hit).answers(PLAYERS.get(attacker), PLAYERS.get(victim), Lawfulness.CRIME);
            if (recorded) {
                ((RecordedAttack) hit).inLives(lives[attacker], lives[victim]);
            }
            return hit;
        }
    }
}
