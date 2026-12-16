package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.assertj.core.api.Assertions;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Wolf;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

/** When the harm an entity deals now was begun: what was set going is as old as it is, the rest begins as it lands. */
class HarmBegunTest {

    private static final long NOW = 9_000L;

    @ParameterizedTest(name = "{0} was begun as old as it is")
    @DisplayName("an arrow, lit TNT, a cloud and a falling block were begun when they were set going")
    @ValueSource(classes = {Arrow.class, TNTPrimed.class, AreaEffectCloud.class, FallingBlock.class})
    void whatWasSetGoingIsAsOldAsItIs(Class<? extends Entity> kind) {
        Entity setGoing = aged(kind, 70);

        Assertions.assertThat(HarmBegun.at(setGoing, NOW)).isEqualTo(NOW - 70);
    }

    @ParameterizedTest(name = "{0} begins as it lands")
    @DisplayName("a player's blade, a wolf's bite and a crystal begin as they land, however old the entity")
    @ValueSource(classes = {Player.class, Wolf.class, EnderCrystal.class})
    void theRestBeginsAsItLands(Class<? extends Entity> kind) {
        Entity dealer = aged(kind, 70);

        Assertions.assertThat(HarmBegun.at(dealer, NOW)).isEqualTo(NOW);
    }

    @ParameterizedTest(name = "an age of {0} reads as none")
    @DisplayName("an age below nothing is read as nothing")
    @ValueSource(ints = {-1, -500})
    void aNegativeAgeIsNone(int age) {
        Assertions.assertThat(HarmBegun.at(aged(TNTPrimed.class, age), NOW)).isEqualTo(NOW);
    }

    private static Entity aged(Class<? extends Entity> kind, int ticksLived) {
        Entity entity = Mockito.mock(kind);
        Mockito.when(entity.getTicksLived()).thenReturn(ticksLived);
        return entity;
    }
}
