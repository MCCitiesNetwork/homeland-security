package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/** Who is in a fight with another person right now: what refuses a duel, a duel's end and a change of consent. */
class CombatStateTest {

    private static final UUID WOLF = UUID.nameUUIDFromBytes("a-wolf".getBytes(StandardCharsets.UTF_8));
    private static final LocationDto WHERE = LocationDto.of(Players.OVERWORLD, 10.5D, 64.0D, -3.25D);
    private static final byte[] NOTHING = new byte[0];

    private final FightManagerImp fights = new FightManagerImp();
    private final Server server = Mockito.mock(Server.class);

    @Test
    void twoPlayersTradingBlowsAreBothInCombat() {
        online(Players.ALICE, Players.BOB);
        route(hit(Players.ALICE, Players.BOB));

        Assertions.assertThat(inCombat(Players.ALICE)).isTrue();
        Assertions.assertThat(inCombat(Players.BOB)).isTrue();
        Assertions.assertThat(inCombat(Players.CARL)).isFalse();
    }

    @Test
    @DisplayName("fighting names both sides of a brawl, and a pet's owner for its bite")
    void fightingNamesWhoTheyFight() {
        online(Players.ALICE, Players.BOB, Players.CARL);
        route(hit(Players.ALICE, Players.BOB));
        route(bite(WOLF, Players.CARL, Players.BOB));

        Assertions.assertThat(fighting(Players.BOB)).hasValueSatisfying(
                fighting -> Assertions.assertThat(fighting.opponents()).containsExactlyInAnyOrder(Players.ALICE, Players.CARL));
        Assertions.assertThat(fighting(Players.ALICE)).hasValueSatisfying(
                fighting -> Assertions.assertThat(fighting.opponents()).containsExactly(Players.BOB));
        Assertions.assertThat(fighting(Players.CARL)).hasValueSatisfying(
                fighting -> Assertions.assertThat(fighting.opponents()).containsExactly(Players.BOB));
    }

    @Test
    @DisplayName("fighting names nobody from before the player's own death")
    void fightingForgetsTheirDeath() {
        online(Players.ALICE, Players.BOB, Players.CARL);
        route(hit(Players.BOB, Players.ALICE));
        route(carlKillsAlice());
        route(hit(Players.ALICE, Players.CARL));

        Assertions.assertThat(fighting(Players.ALICE)).hasValueSatisfying(
                fighting -> Assertions.assertThat(fighting.opponents()).containsExactly(Players.CARL));
        Assertions.assertThat(fighting(Players.ALICE).orElseThrow().lastActivityAtEpochMs()).isPositive();
        Assertions.assertThat(fighting(Players.ALICE).orElseThrow().opponents()).doesNotContain(Players.BOB);
    }

    @Test
    @DisplayName("somebody who died in a fight that goes on is out of combat until they are hit again")
    void theDeadAreOutOfCombatUntilHitAgain() {
        online(Players.ALICE, Players.BOB);
        route(hit(Players.ALICE, Players.BOB));
        route(WeaponAttackDto.of(TimestampDto.now(), Players.ALICE, Players.BOB, WHERE, true, 16.0D, true, NOTHING));

        Assertions.assertThat(inCombat(Players.BOB)).as("back from the dead, free to withdraw consent").isFalse();
        Assertions.assertThat(inCombat(Players.ALICE)).isTrue();

        route(hit(Players.ALICE, Players.BOB));
        Assertions.assertThat(inCombat(Players.BOB)).isTrue();
    }

    @Test
    @DisplayName("a zombie's bite is not a fight with another person")
    void aCreaturesBiteIsNotCombat() {
        online(Players.BOB);
        route(EntityAttackDto.of(TimestampDto.now(), Players.BOB, WHERE, true, 3.0D, false, "ZOMBIE"));

        Assertions.assertThat(inCombat(Players.BOB)).isFalse();
    }

    @Test
    @DisplayName("somebody whose wolf is biting a player is in combat, and so is the player bitten")
    void anOwnerWhoseWolfIsFightingIsInCombat() {
        // Read under the wolf, ALICE was in no fight at all: she could start a duel, end one, or
        // change her consent while her wolf killed somebody.
        online(Players.ALICE, Players.BOB);
        route(bite(WOLF, Players.ALICE, Players.BOB));

        Assertions.assertThat(inCombat(Players.ALICE)).isTrue();
        Assertions.assertThat(inCombat(Players.BOB)).isTrue();
    }

    @Test
    @DisplayName("somebody whose wolf is being hit by a player is in combat")
    void anOwnerWhoseWolfIsBeingHitIsInCombat() {
        online(Players.ALICE, Players.BOB);
        // The wolf has not bitten anybody: the hit itself says whose side it landed on.
        WeaponAttackDto onTheWolf = WeaponAttackDto.of(TimestampDto.now(), Players.BOB, WOLF, WHERE, true, 4.0D, false, NOTHING);
        ((RecordedAttack) onTheWolf).answers(Players.BOB, Players.ALICE, Lawfulness.CRIME);
        route(onTheWolf);

        Assertions.assertThat(inCombat(Players.ALICE)).isTrue();
    }

    @Test
    @DisplayName("a wolf struck while its owner is dead holds whoever struck it, and its owner once back: its fight is still going")
    void aPetStruckWhileItsOwnerIsDeadHoldsTheStrikerAndTheOwnerBack() {
        online(Players.ALICE, Players.BOB, Players.CARL);
        route(carlKillsAlice());
        WeaponAttackDto onTheWolf = WeaponAttackDto.of(TimestampDto.now(), Players.BOB, WOLF, WHERE, true, 4.0D, false, NOTHING);
        ((RecordedAttack) onTheWolf).answers(Players.BOB, Players.ALICE, Lawfulness.CRIME);
        // Struck while she is dead: on the life Carl ended.
        ((RecordedAttack) onTheWolf).inLives(0, 0);
        route(onTheWolf);

        Assertions.assertThat(inCombat(Players.BOB)).as("who struck it").isTrue();
        Assertions.assertThat(inCombat(Players.ALICE)).as("its owner, back: somebody whose wolf is fighting is in combat").isTrue();
    }

    @Test
    @DisplayName("a wolf whose owner has logged out is a creature: the player it bites is not in combat")
    void aWolfWithNobodyOnlineBehindItIsNotCombat() {
        online(Players.BOB);
        route(bite(WOLF, Players.ALICE, Players.BOB));

        Assertions.assertThat(inCombat(Players.BOB)).isFalse();
    }

    @Test
    @DisplayName("a wolf's bite joins the fight its owner is already in, not a fight of its own")
    void aPetsHitJoinsItsOwnersFight() {
        // ALICE is brawling with BOB when her wolf bites CARL, who is in no fight. Looked up under
        // the wolf, that bite opened a second fight, and a death there could not see ALICE's own blows.
        online(Players.ALICE, Players.BOB, Players.CARL);
        route(hit(Players.ALICE, Players.BOB));
        route(bite(WOLF, Players.ALICE, Players.CARL));

        Assertions.assertThat(fights.fights()).hasSize(1);
    }

    @Test
    @DisplayName("a burn somebody left behind when they died holds the one burning in combat, not them in the life they are living")
    void harmLeftBehindIsNoFightOfTheirs() {
        online(Players.ALICE, Players.BOB, Players.CARL);
        route(carlKillsAlice());
        AttackDto burn = hit(Players.ALICE, Players.BOB);
        ((RecordedAttack) burn).answers(Players.ALICE, Players.BOB, Lawfulness.CRIME);
        // Lit in the life Carl ended.
        ((RecordedAttack) burn).inLives(0, 0);
        route(burn);

        Assertions.assertThat(inCombat(Players.ALICE)).as("who lit it, back").isFalse();
        Assertions.assertThat(inCombat(Players.BOB)).as("who is burning").isTrue();
    }

    @Test
    @DisplayName("the survivor of a killing is out of the fight with the dead player, whose blows dealt alive hold them in nothing")
    void theSurvivorIsDoneWithTheDead() {
        online(Players.ALICE, Players.CARL);
        AttackDto aliceHitsCarl = hit(Players.ALICE, Players.CARL);
        ((RecordedAttack) aliceHitsCarl).answers(Players.ALICE, Players.CARL, Lawfulness.CRIME);
        ((RecordedAttack) aliceHitsCarl).inLives(0, 0);
        route(aliceHitsCarl);
        Assertions.assertThat(inCombat(Players.CARL)).isTrue();

        route(carlKillsAlice());

        Assertions.assertThat(fighting(Players.CARL)).as("Carl, who killed her").isEmpty();
        Assertions.assertThat(inCombat(Players.CARL)).isFalse();
    }

    private static AttackDto carlKillsAlice() {
        WeaponAttackDto kill = WeaponAttackDto.of(TimestampDto.now(), Players.CARL, Players.ALICE, WHERE, true, 20.0D, true, NOTHING);
        ((RecordedAttack) kill).answers(Players.CARL, Players.ALICE, Lawfulness.CRIME);
        ((RecordedAttack) kill).inLives(0, 0);
        return kill;
    }

    private boolean inCombat(UUID player) {
        return CombatState.isInCombat(fights, () -> FightLimits.DEFAULT, server, player);
    }

    private Optional<CombatState.Fighting> fighting(UUID player) {
        return CombatState.fighting(fights, () -> FightLimits.DEFAULT, server, player);
    }

    private void route(AttackDto attack) {
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, attack, FirstExchangeObserver.NONE, _ -> 0);
    }

    private void online(UUID... players) {
        for (UUID player : players) {
            Mockito.when(server.getPlayer(player)).thenReturn(Mockito.mock(Player.class));
        }
    }

    private static AttackDto hit(UUID attacker, UUID victim) {
        return WeaponAttackDto.of(TimestampDto.now(), attacker, victim, WHERE, true, 4.0D, false, NOTHING);
    }

    private static AttackDto bite(UUID pet, UUID owner, UUID victim) {
        WeaponAttackDto bite = WeaponAttackDto.of(TimestampDto.now(), pet, victim, WHERE, true, 4.0D, false, NOTHING);
        ((RecordedAttack) bite).answers(owner, victim, Lawfulness.CRIME);
        return bite;
    }
}
