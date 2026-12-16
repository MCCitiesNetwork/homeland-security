package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/** The one answer to who answers for an entity, which the recorder, the kill limit and the death all ask. */
class WhoAnswersTest {

    private static final UUID WOLF = UUID.fromString("0d09f00d-0000-4000-8000-00000000d09f");

    private final Player alice = player(Players.ALICE);

    @Test
    void aPlayerAnswersForThemselves() {
        Assertions.assertThat(WhoAnswers.forAttacker(alice)).contains(Players.ALICE);
        Assertions.assertThat(WhoAnswers.forVictim(alice)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("an arrow is its shooter's, and a wolf's shooter is its owner")
    void aProjectileIsItsShooters() {
        Arrow arrow = Mockito.mock(Arrow.class);
        Mockito.when(arrow.getShooter()).thenReturn(alice);

        Assertions.assertThat(WhoAnswers.forAttacker(arrow)).contains(Players.ALICE);
    }

    @Test
    @DisplayName("a pet is its owner's, on either side of a hit")
    void aPetIsItsOwners() {
        Wolf wolf = wolf(Players.ALICE);

        Assertions.assertThat(WhoAnswers.forAttacker(wolf)).contains(Players.ALICE);
        Assertions.assertThat(WhoAnswers.forVictim(wolf)).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a wolf nobody owns is a creature: nobody answers for it, and it is on nobody's side but its own")
    void anUnownedPetIsACreature() {
        Wolf stray = wolf(null);

        Assertions.assertThat(WhoAnswers.forAttacker(stray)).isEmpty();
        Assertions.assertThat(WhoAnswers.forVictim(stray)).isEqualTo(WOLF);
    }

    @Test
    @DisplayName("lit TNT is its lighter's, and TNT nobody lit is nobody's")
    void litTntIsItsLighters() {
        TNTPrimed lit = Mockito.mock(TNTPrimed.class);
        Mockito.when(lit.getSource()).thenReturn(alice);
        TNTPrimed trap = Mockito.mock(TNTPrimed.class);

        Assertions.assertThat(WhoAnswers.forAttacker(lit)).contains(Players.ALICE);
        Assertions.assertThat(WhoAnswers.forAttacker(trap)).isEmpty();
    }

    @Test
    @DisplayName("TNT set off by TNT somebody lit is still theirs")
    void aChainOfTntKeepsItsLighter() {
        TNTPrimed first = Mockito.mock(TNTPrimed.class);
        Mockito.when(first.getSource()).thenReturn(alice);
        TNTPrimed second = Mockito.mock(TNTPrimed.class);
        Mockito.when(second.getSource()).thenReturn(first);

        Assertions.assertThat(WhoAnswers.forAttacker(second)).contains(Players.ALICE);
    }

    @Test
    void aCreatureAndNothingAtAllAreNobodys() {
        Assertions.assertThat(WhoAnswers.forAttacker(Mockito.mock(Zombie.class))).isEmpty();
    }

    private static Player player(UUID id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        return player;
    }

    private static Wolf wolf(UUID owner) {
        Wolf wolf = Mockito.mock(Wolf.class);
        Mockito.when(wolf.getUniqueId()).thenReturn(WOLF);
        Mockito.when(wolf.getOwnerUniqueId()).thenReturn(owner);
        return wolf;
    }

    @Test
    @DisplayName("lightning a player called down is theirs, and a storm's is nobody's")
    void lightningIsWhoeverCalledIt() {
        LightningStrike channelled = Mockito.mock(LightningStrike.class);
        Mockito.when(channelled.getCausingPlayer()).thenReturn(alice);
        LightningStrike storm = Mockito.mock(LightningStrike.class);

        Assertions.assertThat(WhoAnswers.forAttacker(channelled)).contains(Players.ALICE);
        Assertions.assertThat(WhoAnswers.forAttacker(storm)).isEmpty();
    }

    @Test
    @DisplayName("what the server says caused the damage is asked first: a crystal somebody set off is theirs")
    void theServersOwnAnswerComesFirst() {
        EnderCrystal crystal = Mockito.mock(EnderCrystal.class);
        DamageSource source = Mockito.mock(DamageSource.class);
        Mockito.when(source.getCausingEntity()).thenReturn(alice);

        Assertions.assertThat(WhoAnswers.forDamage(source, crystal)).contains(Players.ALICE);
    }

    @Test
    @DisplayName("where the server names nobody, the thing that dealt it is asked: lightning names only the bolt")
    void whereTheServerSaysNothingTheDamagerIsAsked() {
        LightningStrike channelled = Mockito.mock(LightningStrike.class);
        Mockito.when(channelled.getCausingPlayer()).thenReturn(alice);

        Assertions.assertThat(WhoAnswers.forDamage(Mockito.mock(DamageSource.class), channelled)).contains(Players.ALICE);
    }

    @Test
    @DisplayName("a block that fell names itself as its cause, and is still nobody's")
    void aCauseNobodyAnswersForIsNobodys() {
        FallingBlock anvil = falling(null);
        DamageSource source = Mockito.mock(DamageSource.class);
        Mockito.when(source.getCausingEntity()).thenReturn(anvil);

        Assertions.assertThat(WhoAnswers.forDamage(source, anvil)).isEmpty();
    }

    @Test
    @DisplayName("an anvil a player made fall is that player's, where the plugin saw them do it")
    void aBlockAPlayerDroppedIsTheirs() {
        FallingBlock anvil = falling(Players.ALICE.toString());
        DamageSource source = Mockito.mock(DamageSource.class);
        Mockito.when(source.getCausingEntity()).thenReturn(anvil);

        Assertions.assertThat(WhoAnswers.forDamage(source, anvil)).contains(Players.ALICE);
    }

    @Test
    @DisplayName("a mark that is no player's id is nobody's")
    void aMarkThatIsNoIdIsNobodys() {
        Assertions.assertThat(WhoAnswers.forAttacker(falling("not-an-id"))).isEmpty();
    }

    /** A falling block carrying this mark, or none. */
    private static FallingBlock falling(@Nullable String mark) {
        PersistentDataContainer data = Mockito.mock(PersistentDataContainer.class);
        Mockito.when(data.get(WhoAnswers.DROPPED_BY, PersistentDataType.STRING)).thenReturn(mark);
        FallingBlock block = Mockito.mock(FallingBlock.class);
        Mockito.when(block.getPersistentDataContainer()).thenReturn(data);
        return block;
    }
}
