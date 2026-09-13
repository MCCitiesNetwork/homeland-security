package net.democracycraft.homelandSecurity.internal.util.database.repo;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.internal.data.LocationDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity.PlayerCorpseDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRule;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.SelfDefenceResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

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
        FightDto recorded = fight().melee(BOB, ALICE).melee(ALICE, BOB).kill(ALICE, BOB).build();

        List<AttackDto> asTheDatabaseReturnsThem = new ArrayList<>(recorded.getAttacks());
        Collections.reverse(asTheDatabaseReturnsThem);

        MurderInvestigationDto loaded = builderWith(asTheDatabaseReturnsThem).build();

        assertThat(loaded.fight().getAttacks())
                .extracting(attack -> attack.getTimestamp().toEpochMilliUtc())
                .isSorted();
        assertThat(loaded.fight().getAttacks())
                .as("sorting must reorder, never drop or invent")
                .containsExactlyInAnyOrderElementsOf(recorded.getAttacks());
    }

    @Test
    @DisplayName("a reloaded self-defence verdict matches the fight as it happened")
    void aReloadedFightIsJudgedAsItHappenedNotAsItWasReturned() {
        // BOB struck first and ALICE killed them: self-defence, and the replay of this fight shows
        // it. Reversed rows made the same fight read as ALICE striking first.
        FightDto recorded = fight().melee(BOB, ALICE).kill(ALICE, BOB).build();

        List<AttackDto> asTheDatabaseReturnsThem = new ArrayList<>(recorded.getAttacks());
        Collections.reverse(asTheDatabaseReturnsThem);

        MurderInvestigationDto loaded = builderWith(asTheDatabaseReturnsThem).build();

        assertThat(SelfDefenceResolver.isSelfDefence(loaded.fight(), BOB, AttributionRule.DEFAULT))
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
                .corpse(new PlayerCorpseDtoImp(
                        INVESTIGATION,
                        CORPSE,
                        TimestampDto.of(CREATED_AT_MS),
                        new LocationDtoImp(118.5D, 71.0D, -240.5D, WORLD),
                        BOB
                ));
        return builder.addAllAttacks(attackRows);
    }
}
