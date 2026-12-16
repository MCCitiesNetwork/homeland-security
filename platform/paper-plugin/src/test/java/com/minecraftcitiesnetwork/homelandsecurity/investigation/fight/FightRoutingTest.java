package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.mockito.Mockito;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Which open fight a hit joins, and what a participant in no fight gets. The limits are the ones
 * the router is handed, the built-in ones unless a test says otherwise.
 */
class FightRoutingTest {

    private static final LocationDto HERE = LocationDto.of(Players.OVERWORLD, 0.0D, 64.0D, 0.0D);
    private static final LocationDto FAR_AWAY = LocationDto.of(Players.OVERWORLD, 5_000.0D, 64.0D, 0.0D);

    private static final Supplier<FightLimits> LIMITS = () -> FightLimits.DEFAULT;

    private final FightManagerImp fights = new FightManagerImp();

    @Test
    @DisplayName("somebody in no fight is in none, and a death there closes a fresh, empty one")
    void somebodyInNoFightIsInNone() {
        Assertions.assertThat(FightRouting.findOpenFightForParticipant(fights, LIMITS, Players.ALICE)).isEmpty();
        Assertions.assertThat(FightRouting.findOpenFightForParticipant(fights, LIMITS, Players.ALICE, HERE)).isEmpty();
        Assertions.assertThat(FightRouting.closeOrCreateFallbackFight(fights, LIMITS, Players.ALICE).attacks()).isEmpty();
    }

    @Test
    @DisplayName("a hit far from the fight somebody is in starts a fight of its own")
    void aHitFarAwayIsAnotherFight() {
        FightRouting.recordDamage(fights, LIMITS, hit(Players.ALICE, Players.BOB, HERE), FirstExchangeObserver.NONE, _ -> 0);
        FightRouting.recordDamage(fights, LIMITS, hit(Players.CARL, Players.BOB, FAR_AWAY), FirstExchangeObserver.NONE, _ -> 0);

        Assertions.assertThat(fights.fights()).hasSize(2);
        Assertions.assertThat(FightRouting.findOpenFightForParticipant(fights, LIMITS, Players.ALICE, FAR_AWAY))
                .as("ALICE's fight is not near there").isEmpty();
        Assertions.assertThat(FightRouting.findOpenFightForParticipant(fights, LIMITS, Players.ALICE)).as("wherever it is").isPresent();
    }

    @Test
    @DisplayName("a hazard lands in the fight that sent them, however far it threw them")
    void aHazardJoinsItsFightWhereverItLands() {
        FightRouting.recordDamage(fights, LIMITS, hit(Players.ALICE, Players.BOB, HERE), FirstExchangeObserver.NONE, _ -> 0);
        FightRouting.recordDamage(fights, LIMITS, HazardAttackDto.of(TimestampDto.now(), Players.ALICE, Players.BOB, FAR_AWAY,
                6.0D, false, Hazard.FALL, new byte[0]), FirstExchangeObserver.NONE, _ -> 0);

        Assertions.assertThat(fights.fights()).hasSize(1);
        Assertions.assertThat(fights.fights().iterator().next().attacks()).hasSize(2);
    }

    @Test
    @DisplayName("a fight that has seen no hit yet has nowhere to be far from")
    void aFightWithNoHitIsInRangeOfAnything() {
        FightDtoImp quiet = FightDtoImp.start(TimestampDto.now(), UUID.randomUUID());
        quiet.addInvolvedPlayer(Players.ALICE);
        fights.addFight(quiet);

        Assertions.assertThat(quiet.lastAttackLocation()).isEmpty();
        Assertions.assertThat(FightRouting.findOpenFightForParticipant(fights, LIMITS, Players.ALICE, FAR_AWAY)).contains(quiet);
    }

    @Test
    @DisplayName("any registry routes by the limits the router is handed, not by built-in ones")
    void aRegistryThatIsNotOursStillRoutesByTheLimitsItIsHanded() {
        FightManager other = Mockito.mock(FightManager.class, AdditionalAnswers.delegatesTo(fights));
        LocationDto nearby = east(5.0D);
        LocationDto aBitFurther = east(20.0D);
        Supplier<FightLimits> shortRange = () -> new FightLimits(TimeUnit.MINUTES.toMillis(2), 10.0D);

        FightRouting.recordDamage(other, shortRange, hit(Players.ALICE, Players.BOB, HERE), FirstExchangeObserver.NONE, _ -> 0);
        FightRouting.recordDamage(other, shortRange, hit(Players.ALICE, Players.BOB, nearby), FirstExchangeObserver.NONE, _ -> 0);
        Assertions.assertThat(fights.fights()).as("5 blocks is inside 10").hasSize(1);

        FightRouting.recordDamage(other, shortRange, hit(Players.ALICE, Players.BOB, aBitFurther), FirstExchangeObserver.NONE, _ -> 0);
        Assertions.assertThat(fights.fights()).as("15 blocks from the last hit is outside 10").hasSize(2);
    }

    @Test
    @DisplayName("the limits are asked again at each hit")
    void theLimitsAreAskedAtEachDecision() {
        FightLimits[] current = {new FightLimits(TimeUnit.MINUTES.toMillis(2), 10.0D)};
        Supplier<FightLimits> limits = () -> current[0];
        LocationDto aBitFurther = east(20.0D);

        FightRouting.recordDamage(fights, limits, hit(Players.ALICE, Players.BOB, HERE), FirstExchangeObserver.NONE, _ -> 0);
        current[0] = new FightLimits(TimeUnit.MINUTES.toMillis(2), 50.0D);
        FightRouting.recordDamage(fights, limits, hit(Players.ALICE, Players.BOB, aBitFurther), FirstExchangeObserver.NONE, _ -> 0);

        Assertions.assertThat(fights.fights()).hasSize(1);
    }

    /** A place this many blocks east of {@link #HERE}. */
    private static LocationDto east(double blocks) {
        return LocationDto.of(HERE.world(), HERE.x() + blocks, HERE.y(), HERE.z());
    }

    private static WeaponAttackDto hit(UUID attacker, UUID victim, LocationDto where) {
        return WeaponAttackDto.of(TimestampDto.now(), attacker, victim, where, true, 4.0D, false, new byte[0]);
    }
}
