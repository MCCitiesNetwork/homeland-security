package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

/**
 * What telling a bystander costs. At every first blow the notices ask {@link SelfDefenceResolver#mayStepIn}
 * once for each player near enough, on the main thread, and each asks the whole judgement in advance
 * over the fight. Counted, not timed ({@link CountedHit}), so a busy machine cannot fail the test, and
 * a rule that walks the fight once for each hit can.
 */
class MayStepInCostTest {

    private static final long START = 1_735_689_600_000L;
    private static final LocationDto HERE = LocationDto.of(Players.OVERWORLD, 0.5D, 64.0D, 0.5D);
    private static final List<UUID> PLAYERS = IntStream.range(0, 10).mapToObj(index -> Players.named("brawler-" + index)).toList();
    private static final UUID NEWCOMER = Players.named("newcomer");
    private static final UUID BYSTANDER = Players.named("bystander");
    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    @Test
    @DisplayName("telling a bystander about a fight ten times the size reads its hits about ten times as often, not a hundred")
    void tellingCostsAboutTheNumberOfHits() {
        long small = readsToTell(800);
        long large = readsToTell(8_000);

        Assertions.assertThat(large).as("reads for eight thousand hits, against %s for eight hundred", small).isLessThan(15L * small);
        Assertions.assertThat(large).as("reads a hit, for eight thousand").isLessThan(40L * 8_000);
    }

    @Test
    @DisplayName("a step-in that has run out is found to have run out before the judgement is asked")
    void aStepInThatRanOutCostsAFewPasses() {
        AtomicLong reads = new AtomicLong();
        FightDtoImp fight = brawl(reads, 8_000);
        long last = START + 8_000 * 100L;
        fight.addAttack(hit(reads, last, NEWCOMER, PLAYERS.getFirst()));
        fight.addStepInNotice(new StepInNotice(NEWCOMER, PLAYERS.getFirst(), BYSTANDER, last,
                Optional.of(new StepInNotice.Lives(0, 0, 0))));
        reads.set(0);

        boolean open = SelfDefenceResolver.stepInWindow(fight, fight.stepInNotices().iterator().next(), 0,
                last + RULE.windowMs() + RULE.stepInGraceMs() + 1_000L, RULE).isPresent();

        Assertions.assertThat(open).isFalse();
        Assertions.assertThat(reads.get()).as("reads of eight thousand hits, once the step-in ran out").isLessThan(12L * 8_000);
    }

    /** A brawl of ten players at ten hits a second. */
    private static FightDtoImp brawl(AtomicLong reads, int hits) {
        FightDtoImp fight = FightDtoImp.start(TimestampDto.of(START), UUID.randomUUID());
        Random random = new Random(11);
        IntStream.range(0, hits).forEach(index -> {
            int attacker = random.nextInt(PLAYERS.size());
            int victim = (attacker + 1 + random.nextInt(PLAYERS.size() - 1)) % PLAYERS.size();
            fight.addAttack(hit(reads, START + index * 100L, PLAYERS.get(attacker), PLAYERS.get(victim)));
        });
        return fight;
    }

    /**
     * Reads of the hits while one bystander, who has struck nobody, is asked about a newcomer's first
     * blow on a brawler, in a brawl of ten players at ten hits a second.
     */
    private static long readsToTell(int hits) {
        AtomicLong reads = new AtomicLong();
        FightDtoImp fight = FightDtoImp.start(TimestampDto.of(START), UUID.randomUUID());
        Random random = new Random(11);
        IntStream.range(0, hits).forEach(index -> {
            int attacker = random.nextInt(PLAYERS.size());
            int victim = (attacker + 1 + random.nextInt(PLAYERS.size() - 1)) % PLAYERS.size();
            fight.addAttack(hit(reads, START + index * 100L, PLAYERS.get(attacker), PLAYERS.get(victim)));
        });
        fight.addAttack(hit(reads, START + hits * 100L, NEWCOMER, PLAYERS.getFirst()));
        reads.set(0);

        boolean told = SelfDefenceResolver.mayStepIn(fight, NEWCOMER, PLAYERS.getFirst(), BYSTANDER, 0, RULE);

        Assertions.assertThat(told).as("the whole judgement was asked, not an early refusal").isTrue();
        return reads.get();
    }

    /** A blow of the lives everybody is in. */
    private static CountedHit hit(AtomicLong reads, long atEpochMs, UUID attacker, UUID victim) {
        CountedHit hit = new CountedHit(reads, TimestampDto.of(atEpochMs), attacker, victim, HERE, false);
        hit.answers(attacker, victim, Lawfulness.CRIME);
        hit.inLives(0, 0);
        return hit;
    }
}
