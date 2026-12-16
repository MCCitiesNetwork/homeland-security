package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.RecordedPlayerCorpse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;

/**
 * The builder is where a loaded case gets its fight back, and the one thing the database does not
 * give back is the order the hits were dealt: the attack rows return in engine order, which with
 * UUID keys is no order at all. Every rule downstream - who struck first, which hit was the killing
 * blow - reads the list order as the timeline, so the builder owes them a sorted one.
 * <p>
 * This is the regression behind self-defence false negatives seen on the live server: a 1v1 the
 * replay plainly showed the deceased opening was re-judged as aggression after a restart, because
 * the reloaded fight had its hits shuffled.
 */
class MurderInvestigationDtoBuilderTest {

    private static final UUID INVESTIGATION = UUID.fromString("6c1a9f30-0001-4000-8000-00000000000a");
    private static final UUID FIGHT = UUID.fromString("6c1a9f30-0002-4000-8000-00000000000b");
    private static final UUID CORPSE = UUID.fromString("6c1a9f30-0003-4000-8000-00000000000c");
    private static final UUID WORLD = UUID.fromString("6c1a9f30-0004-4000-8000-00000000000d");

    /** Far from zero and from now, per the fixture rule: a defaulted timestamp must show. */
    private static final long CREATED_AT_MS = 1_735_689_500_000L;

    @Test
    @DisplayName("attacks come back in the order dealt, however the database returned them")
    void attacksAreChronologicalWhateverOrderTheRowsArrivedIn() {
        FightDto recorded = Fights.fight().melee(Players.BOB, Players.ALICE).melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        List<AttackDto> asTheDatabaseReturnsThem = new ArrayList<>(recorded.attacks());
        Collections.reverse(asTheDatabaseReturnsThem);

        MurderInvestigationDto loaded = builderWith(asTheDatabaseReturnsThem).build();

        Assertions.assertThat(loaded.fight().attacks())
                .extracting(attack -> attack.timestamp().toEpochMilliUtc())
                .isSorted();
        Assertions.assertThat(loaded.fight().attacks())
                .as("sorting must reorder, never drop or invent")
                .containsExactlyInAnyOrderElementsOf(recorded.attacks());
    }

    @Test
    @DisplayName("a reloaded self-defence verdict matches the fight as it happened")
    void aReloadedFightIsJudgedAsItHappenedNotAsItWasReturned() {
        // BOB struck first and ALICE killed them: self-defence, and the replay of this fight shows
        // it. Reversed rows made the same fight read as ALICE striking first.
        FightDto recorded = Fights.fight().melee(Players.BOB, Players.ALICE).kill(Players.ALICE, Players.BOB).build();

        List<AttackDto> asTheDatabaseReturnsThem = new ArrayList<>(recorded.attacks());
        Collections.reverse(asTheDatabaseReturnsThem);

        MurderInvestigationDto loaded = builderWith(asTheDatabaseReturnsThem).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(loaded.fight(), Players.BOB, AttributionRule.DEFAULT))
                .as("the verdict recomputed on load must agree with the fight as recorded")
                .isTrue();
    }

    private static MurderInvestigationDtoBuilder builderWith(List<AttackDto> attackRows) {
        MurderInvestigationDtoBuilder builder = new MurderInvestigationDtoBuilder()
                .uniqueIdentifier(INVESTIGATION)
                .titlePlainText("Murder of Bob")
                .status("REPORTED")
                .createdAtEpochMs(CREATED_AT_MS)
                .deathCause(DeathCause.MELEE)
                .fightUniqueIdentifier(FIGHT)
                .corpse(new RecordedPlayerCorpse(
                        INVESTIGATION,
                        CORPSE,
                        TimestampDto.of(CREATED_AT_MS),
                        new LocationDto(118.5D, 71.0D, -240.5D, WORLD),
                        Players.BOB
                ));
        return builder.addAllAttacks(attackRows);
    }
}
