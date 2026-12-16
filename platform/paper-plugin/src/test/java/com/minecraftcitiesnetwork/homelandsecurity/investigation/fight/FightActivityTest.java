package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/** What keeps a fight going: routing reads this to decide a fight has gone quiet. */
class FightActivityTest {

    private static final LocationDto WHERE = LocationDto.of(Players.OVERWORLD, 10.5D, 64.0D, -3.25D);
    private static final byte[] SWORD = {1, 2, 3};

    @Test
    @DisplayName("a zombie's bite and a fall are written into the fight, and neither keeps it going")
    void worldDamageDoesNotKeepAFightAlive() throws InterruptedException {
        FightDtoImp fight = FightDtoImp.start(TimestampDto.of(1_735_689_600_000L), UUID.randomUUID());
        fight.addAttack(WeaponAttackDto.of(TimestampDto.of(1_735_689_601_000L), Players.ALICE, Players.BOB, WHERE, true, 4.0D, false, SWORD));
        long afterThePunch = fight.lastActivityAtEpochMs();

        Thread.sleep(15L);
        fight.addAttack(EntityAttackDto.of(TimestampDto.of(1_735_689_602_000L), Players.BOB, WHERE, true, 3.0D, false, "ZOMBIE"));
        fight.addAttack(AnonymousAttackDto.of(TimestampDto.of(1_735_689_603_000L), Players.BOB, WHERE, true, 6.0D, false));

        Assertions.assertThat(fight.attacks()).as("written all the same").hasSize(3);
        Assertions.assertThat(fight.lastActivityAtEpochMs())
                .as("somebody punched once who is now fighting zombies is not still in that brawl")
                .isEqualTo(afterThePunch);

        fight.addAttack(WeaponAttackDto.of(TimestampDto.of(1_735_689_604_000L), Players.BOB, Players.ALICE, WHERE, true, 4.0D, false, SWORD));
        Assertions.assertThat(fight.lastActivityAtEpochMs()).as("a player's hit does").isGreaterThan(afterThePunch);
    }
}
