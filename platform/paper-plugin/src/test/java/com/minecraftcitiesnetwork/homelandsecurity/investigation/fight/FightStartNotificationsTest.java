package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

/** Which line a fight's opening blow is told with: what it was dealt with, read off the attack. */
class FightStartNotificationsTest {

    @Test
    @DisplayName("an arrow written with no shooter is told as a shot from where it was fired, never as explosives")
    void aShotWithNoShooterIsToldAsAShot() {
        AttackDto arrow = first(Fights.fight().anonymousShotFor(Players.ALICE, Players.BOB));

        Assertions.assertThat(FightStartNotifications.how(arrow, false, Optional.of("Bow"))).isEqualTo(FightStartNotifications.How.SHOT);
        Assertions.assertThat(FightStartNotifications.distanceOf(arrow)).contains(14.5);
        Assertions.assertThat(FightStartNotifications.how(arrow, false, Optional.empty()))
                .as("with nothing known of what fired it, it names no weapon")
                .isEqualTo(FightStartNotifications.How.INDIRECT);
    }

    @Test
    @DisplayName("TNT somebody lit is still told as explosives, and a shot with a shooter as a shot")
    void blastsAndShotsKeepTheirLines() {
        Assertions.assertThat(FightStartNotifications.how(first(Fights.fight().blastFor(Players.ALICE, Players.BOB, 6.0)), false, Optional.empty()))
                .isEqualTo(FightStartNotifications.How.EXPLOSIVE);
        Assertions.assertThat(FightStartNotifications.how(first(Fights.fight().shot(Players.ALICE, Players.BOB)), false, Optional.of("Bow")))
                .isEqualTo(FightStartNotifications.How.SHOT);
        Assertions.assertThat(FightStartNotifications.how(first(Fights.fight().punch(Players.ALICE, Players.BOB)), false, Optional.empty()))
                .isEqualTo(FightStartNotifications.How.UNARMED);
    }

    private static AttackDto first(Fights fight) {
        return List.copyOf(fight.build().attacks()).get(0);
    }
}
