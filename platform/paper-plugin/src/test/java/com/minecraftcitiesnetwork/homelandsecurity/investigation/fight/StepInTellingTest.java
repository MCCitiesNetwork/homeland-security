package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillingBlows;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;

/**
 * Who near an attack is told they may step in, and the lives each notice is told in: Bob attacks
 * Carl, and Alice stands beside them.
 */
class StepInTellingTest {

    private static final LocationDto HERE = LocationDto.of(Players.OVERWORLD, 10.0D, 64.0D, 10.0D);

    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);
    private final World world = Mockito.mock(World.class);
    private final Server server = Mockito.mock(Server.class);
    private final Player alice = player(Players.ALICE);
    private final Player bob = player(Players.BOB);
    private final Player carl = player(Players.CARL);
    private final PlayerLives lives = new PlayerLives();
    private final FightManagerImp fights = new FightManagerImp();
    private final FightStartNotifications notifications = new FightStartNotifications(server, StepInTellingTest::settings, lives);

    StepInTellingTest() {
        bukkit.when(() -> Bukkit.getWorld(Players.OVERWORLD)).thenReturn(world);
        Mockito.when(world.getPlayers()).thenReturn(List.of(alice, bob, carl));
    }

    @AfterEach
    void closeStatics() {
        bukkit.close();
    }

    @Test
    @DisplayName("every notice written says the life of each of the three it was told in")
    void everyNoticeCarriesItsLives() {
        lives.died(Players.ALICE, 10L);
        lives.died(Players.CARL, 20L);
        lives.died(Players.CARL, 30L);

        blow(0, 2);

        Assertions.assertThat(notices()).singleElement().satisfies(notice -> {
            Assertions.assertThat(notice.bystander()).isEqualTo(Players.ALICE);
            Assertions.assertThat(notice.lives()).contains(new StepInNotice.Lives(0, 2, 1));
        });
    }

    @Test
    @DisplayName("a bystander told in a life that has ended is told again, in the life they came back to, by the next blow")
    void aReturnedBystanderIsToldAgain() {
        blow(0, 0);
        lives.died(Players.ALICE, 10L);
        blow(0, 0);

        Assertions.assertThat(notices()).extracting(notice -> notice.lives().orElseThrow().bystanderLife()).containsExactly(0, 1);
    }

    @Test
    @DisplayName("a bystander still in the life they were told in is not told again by the next blow")
    void aBystanderIsToldOnceALife() {
        blow(0, 0);
        blow(0, 0);
        blow(0, 0);

        Assertions.assertThat(notices()).hasSize(1);
    }

    @Test
    @DisplayName("harm Bob left behind when he died tells nobody again: it is no blow of the exchange going on now")
    void harmLeftBehindTellsNobodyAgain() {
        blow(0, 0);
        AttackDto carlKillsBob = EntityAttackDto.of(TimestampDto.now(), Players.BOB, HERE, true, 20.0D, true, "TNT");
        ((RecordedAttack) carlKillsBob).answers(Players.CARL, Players.BOB, Lawfulness.CRIME);
        ((RecordedAttack) carlKillsBob).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, carlKillsBob, notifications, _ -> 0);
        lives.died(Players.ALICE, 10L);
        // A burn Bob lit before Carl killed him.
        blow(0, 0);

        Assertions.assertThat(notices()).extracting(notice -> notice.lives().orElseThrow().bystanderLife()).containsExactly(0);
    }

    @Test
    @DisplayName("a bystander whose death the fight does not hold is told in the life the server knows them to be in")
    void aDeathTheFightDoesNotHoldIsKnownToTheTelling() {
        // Alice is told, and steps in: she and Bob are trading blows.
        blow(0, 0);
        AttackDto aliceHitsBob = EntityAttackDto.of(TimestampDto.now(), Players.BOB, HERE, true, 1.0D, false, "TNT");
        ((RecordedAttack) aliceHitsBob).answers(Players.ALICE, Players.BOB, Lawfulness.CRIME);
        ((RecordedAttack) aliceHitsBob).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, aliceHitsBob, notifications, _ -> 0);
        // Her own TNT kills her, which the fight never holds. Back, she is in no exchange with him, and
        // his next blow tells her again. Read off the hits, she was still in her first life, trading
        // blows with him, and was told nothing.
        lives.died(Players.ALICE, 10L);
        blow(0, 0);

        Assertions.assertThat(notices()).filteredOn(notice -> notice.bystander().equals(Players.ALICE))
                .extracting(notice -> notice.lives().orElseThrow().bystanderLife()).containsExactly(0, 1);
    }

    @Test
    @DisplayName("a victim who opened on the attacker in a life whose exchange is still going is not told they may defend themselves")
    void aVictimWhoOpenedIsNotPromisedSelfDefence() {
        // Carl opens on Bob; a zombie kills Carl; back, Carl is attacked by Bob.
        AttackDto carlHitsBob = EntityAttackDto.of(TimestampDto.now(), Players.BOB, HERE, true, 1.0D, false, "TNT");
        ((RecordedAttack) carlHitsBob).answers(Players.CARL, Players.BOB, Lawfulness.CRIME);
        ((RecordedAttack) carlHitsBob).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, carlHitsBob, notifications, _ -> 0);
        AttackDto zombie = EntityAttackDto.of(TimestampDto.now(), Players.CARL, HERE, true, 20.0D, true, "ZOMBIE");
        ((RecordedAttack) zombie).answeredByNobody(Players.CARL, Lawfulness.CRIME);
        ((RecordedAttack) zombie).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, zombie, notifications, _ -> 0);
        // What the recorder does at every death of a player.
        fights.fights().stream().map(FightDtoImp.class::cast)
                .forEach(fight -> fight.lifeEnded(Players.CARL, 0, TimestampDto.now().toEpochMilliUtc()));
        Mockito.clearInvocations(carl);
        blow(0, 1);

        ArgumentCaptor<Component> told = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(carl, Mockito.atLeastOnce()).sendMessage(told.capture());
        List<String> lines = told.getAllValues().stream().map(line -> PlainTextComponentSerializer.plainText().serialize(line)).toList();
        Assertions.assertThat(lines).as("what Carl is told").anyMatch(line -> line.contains("no-promise") || line.contains("is attacking you"))
                .noneMatch(line -> line.contains("defend yourself") || line.endsWith("started-victim-explosive"));
    }

    @Test
    @DisplayName("a fight opened on somebody who consented is told like any other: both sides, and whoever may step in")
    void aConsentOpeningIsTold() {
        blow(Lawfulness.CONSENT);

        Assertions.assertThat(notices()).extracting(StepInNotice::bystander).containsExactly(Players.ALICE);
        Assertions.assertThat(linesTo(carl)).as("what Carl is told").isNotEmpty();
        Assertions.assertThat(linesTo(bob)).as("what Bob is told").isNotEmpty();
    }

    @Test
    @DisplayName("a fight opened in a place that makes no case tells nobody: nothing there is a crime to promise about")
    void aPlaceOpeningTellsNobody() {
        blow(Lawfulness.PLACE);

        Assertions.assertThat(notices()).isEmpty();
        Assertions.assertThat(linesTo(carl)).isEmpty();
        Assertions.assertThat(linesTo(bob)).isEmpty();
        Assertions.assertThat(linesTo(alice)).isEmpty();
    }

    @Test
    @DisplayName("a duel's blow starts no fight, so it tells nobody")
    void aDuelOpeningTellsNobody() {
        blow(Lawfulness.DUEL);

        Assertions.assertThat(notices()).isEmpty();
        Assertions.assertThat(linesTo(carl)).isEmpty();
        Assertions.assertThat(linesTo(bob)).isEmpty();
    }

    @Test
    @DisplayName("Alice, told, steps in on Bob: she is told she stepped in, Bob that fighting back is no defence, and nobody may defend Bob")
    void aStepInIsToldAsOne() {
        blow(0, 0);
        Mockito.clearInvocations(alice, bob, carl);
        AttackDto aliceHitsBob = EntityAttackDto.of(TimestampDto.now(), Players.BOB, HERE, true, 1.0D, false, "TNT");
        ((RecordedAttack) aliceHitsBob).answers(Players.ALICE, Players.BOB, Lawfulness.CRIME);
        ((RecordedAttack) aliceHitsBob).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, aliceHitsBob, notifications, _ -> 0);

        // Read off the shipped lines, whichever test loaded them first.
        Assertions.assertThat(linesTo(alice)).as("what Alice is told").singleElement().asString()
                .satisfiesAnyOf(line -> Assertions.assertThat(line).isEqualTo(MessageKeys.FIGHT_STEPPED_IN),
                        line -> Assertions.assertThat(line).contains("You stepped in to defend"));
        Assertions.assertThat(linesTo(bob)).as("what Bob is told").singleElement().asString()
                .satisfiesAnyOf(line -> Assertions.assertThat(line).isEqualTo(MessageKeys.FIGHT_STEPPED_IN_AGAINST),
                        line -> Assertions.assertThat(line).contains("Fighting back is not self-defence"));
        Assertions.assertThat(linesTo(carl)).as("what Carl is told").isEmpty();
        Assertions.assertThat(notices()).extracting(StepInNotice::attacker).containsOnly(Players.BOB);
    }

    @Test
    @DisplayName("Bob kills Carl, whom nobody else fought: the fight goes on through the grace, and Alice stepping in is told so and cleared")
    void aStepInAfterTheDeathFindsItsFight() {
        blow(0, 0);
        // The death, as the death listener has it: the recorder tells every fight, the fight closes as
        // the case's record, its killing blow is stamped, and what goes on is carried on.
        TimestampDto diedAt = TimestampDto.now();
        fights.fights().stream().map(FightDtoImp.class::cast).forEach(fight -> fight.lifeEnded(Players.CARL, 0, diedAt.toEpochMilliUtc()));
        FightDto closed = FightRouting.closeOrCreateFallbackFight(fights, () -> FightLimits.DEFAULT, Players.CARL);
        KillingBlows.stamp(closed, Players.CARL, AttributionRule.DEFAULT, diedAt);
        FightRouting.carryOn(fights, closed, Players.CARL, AttributionRule.DEFAULT);
        lives.died(Players.CARL, 10L);
        Mockito.clearInvocations(alice, bob, carl);

        hit(Players.ALICE, Players.BOB, false);

        Assertions.assertThat(linesTo(alice)).as("what Alice is told").singleElement().asString()
                .satisfiesAnyOf(line -> Assertions.assertThat(line).isEqualTo(MessageKeys.FIGHT_STEPPED_IN),
                        line -> Assertions.assertThat(line).contains("You stepped in to defend"));
        hit(Players.ALICE, Players.BOB, true);
        FightDto carried = FightRouting.findOpenFightForParticipant(fights, () -> FightLimits.DEFAULT, Players.BOB).orElseThrow();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(carried, Players.BOB, Players.ALICE, AttributionRule.DEFAULT)).isTrue();
    }

    @Test
    @DisplayName("with no grace after a death, Bob killing Carl, whom nobody else fought, leaves no fight going on")
    void noGraceCarriesNothingOn() {
        blow(0, 0);
        TimestampDto diedAt = TimestampDto.now();
        FightDto closed = FightRouting.closeOrCreateFallbackFight(fights, () -> FightLimits.DEFAULT, Players.CARL);
        KillingBlows.stamp(closed, Players.CARL, AttributionRule.DEFAULT, diedAt);

        FightRouting.carryOn(fights, closed, Players.CARL, new AttributionRule(30_000L, 0.8D, true, 0L));

        Assertions.assertThat(fights.fights()).as("nobody can step in after the death, so nothing needs the fight").isEmpty();
    }

    /** A blast one sets off on the other, in their first lives. */
    private void hit(UUID by, UUID on, boolean lethal) {
        AttackDto hit = EntityAttackDto.of(TimestampDto.now(), on, HERE, true, 1.0D, lethal, "TNT");
        ((RecordedAttack) hit).answers(by, on, Lawfulness.CRIME);
        ((RecordedAttack) hit).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, hit, notifications, _ -> 0);
    }

    private static List<String> linesTo(Player player) {
        ArgumentCaptor<Component> told = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(player, Mockito.atLeast(0)).sendMessage(told.capture());
        return told.getAllValues().stream().map(line -> PlainTextComponentSerializer.plainText().serialize(line)).toList();
    }

    /** Bob hits Carl, for this reason, in their first lives. */
    private void blow(Lawfulness why) {
        AttackDto hit = EntityAttackDto.of(TimestampDto.now(), Players.CARL, HERE, true, 1.0D, false, "TNT");
        ((RecordedAttack) hit).answers(Players.BOB, Players.CARL, why);
        ((RecordedAttack) hit).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, hit, notifications, _ -> 0);
    }

    private List<StepInNotice> notices() {
        return fights.fights().stream().flatMap(fight -> fight.stepInNotices().stream()).toList();
    }

    /** Bob hits Carl, in these lives of theirs. */
    private void blow(int bobsLife, int carlsLife) {
        // A blast Bob set off: no item to read, which needs a running server.
        AttackDto hit = EntityAttackDto.of(TimestampDto.now(), Players.CARL, HERE, true, 1.0D, false, "TNT");
        ((RecordedAttack) hit).answers(Players.BOB, Players.CARL, Lawfulness.CRIME);
        ((RecordedAttack) hit).inLives(bobsLife, carlsLife);
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, hit, notifications, _ -> 0);
    }

    private Player player(UUID id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        Mockito.when(player.getLocation()).thenReturn(new Location(world, 11.0D, 64.0D, 10.0D));
        Mockito.when(player.getName()).thenReturn(Players.nameOf(id));
        Mockito.when(server.getPlayer(id)).thenReturn(player);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
        return player;
    }

    private static InvestigationLifecycleSettings settings() {
        InvestigationLifecycleSettings settings = Mockito.mock(InvestigationLifecycleSettings.class);
        Mockito.when(settings.deathAttributionWindowSeconds()).thenReturn(30);
        Mockito.when(settings.blameFairShareFraction()).thenReturn(0.8D);
        Mockito.when(settings.allowDefendingOthers()).thenReturn(true);
        Mockito.when(settings.stepInGraceSeconds()).thenReturn(10);
        Mockito.when(settings.defendOthersNoticeRadiusBlocks()).thenReturn(32.0D);
        return settings;
    }
}
