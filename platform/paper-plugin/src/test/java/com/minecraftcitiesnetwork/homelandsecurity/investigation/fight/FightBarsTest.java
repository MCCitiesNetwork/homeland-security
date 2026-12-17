package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelManager;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillingBlows;
import com.minecraftcitiesnetwork.homelandsecurity.text.ActionBarAlert;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** The bar a player sees while in a fight or a duel, and the line that flashes when it ends. */
class FightBarsTest {

    private static final LocationDto WHERE = LocationDto.of(Players.OVERWORLD, 10.5D, 64.0D, -3.25D);
    private static final long WINDOW_MS = 30_000L;

    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);
    private final Server server = Mockito.mock(Server.class);
    private final FightManagerImp fights = new FightManagerImp();
    private final List<String> flashed = new ArrayList<>();
    private final AtomicLong duelClock = new AtomicLong(1_000_000L);
    private final AtomicLong fightClock = new AtomicLong();
    private final Player alice = player(Players.ALICE, "Alice");
    private final Player bob = player(Players.BOB, "Bob");
    private final Player carl = player(Players.CARL, "Carl");

    private boolean fightBar = true;
    private boolean duelBar = true;

    private final ActionBarAlert alerts = (_, line, _) -> flashed.add(plain(line));
    private final DuelManager duels = new DuelManager(
            server, () -> new DuelSettings(60, 300, 10, true, true, 2.0D, 1, duelBar), duelClock::get, _ -> { }, alerts);
    private final FightBars bars = new FightBars(
            server, () -> fights, () -> new FightLimits(WINDOW_MS, 100.0D), () -> duels, () -> lifecycle(fightBar),
            () -> new DuelSettings(60, 300, 10, true, true, 2.0D, 1, duelBar), alerts, fightClock::get, new PlayerLives());

    @BeforeAll
    static void loadMessages() throws IOException {
        try (InputStream stream = FightBarsTest.class.getResourceAsStream("/messages.yml")) {
            Assertions.assertThat(stream).isNotNull();
            Messages.apply(ConfigYaml.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8)));
        }
    }

    @BeforeEach
    void everybodyIsOnline() {
        bukkit.when(() -> Bukkit.createProfile(ArgumentMatchers.any(UUID.class))).thenReturn(Mockito.mock(PlayerProfile.class));
        bukkit.when(() -> Bukkit.getOfflinePlayer(ArgumentMatchers.any(UUID.class))).thenAnswer(ask -> {
            OfflinePlayer saved = server.getOfflinePlayer(ask.<UUID>getArgument(0));
            return saved != null ? saved : Mockito.mock(OfflinePlayer.class);
        });
        Mockito.doReturn(List.of(alice, bob, carl)).when(server).getOnlinePlayers();
        Mockito.when(server.getPlayer(Players.ALICE)).thenReturn(alice);
        Mockito.when(server.getPlayer(Players.BOB)).thenReturn(bob);
        Mockito.when(server.getPlayer(Players.CARL)).thenReturn(carl);
        bukkit.when(() -> Bukkit.getPlayer(ArgumentMatchers.any(UUID.class))).thenAnswer(ask -> server.getPlayer(ask.<UUID>getArgument(0)));
    }

    @AfterEach
    void releaseTheStatics() {
        bukkit.close();
    }

    @Test
    @DisplayName("a player in a fight sees a bar naming the other, full at the hit and half full halfway")
    void aFightShowsABar() {
        hit(Players.ALICE, Players.BOB);
        FightDtoImp fight = openFightOf(Players.ALICE);

        fightClock.set(fight.lastActivityAtEpochMs());
        bars.tick();
        BossBar first = shownTo(alice);
        Assertions.assertThat(plain(first.name())).contains("Bob");
        Assertions.assertThat(first.progress()).isEqualTo(1.0F);
        Assertions.assertThat(plain(shownTo(bob).name())).contains("Alice");

        fightClock.set(fight.lastActivityAtEpochMs() + WINDOW_MS / 2);
        bars.tick();
        Assertions.assertThat(first.progress()).isEqualTo(0.5F);
        Mockito.verify(alice, Mockito.times(1)).showBossBar(ArgumentMatchers.any(BossBar.class));
    }

    @Test
    @DisplayName("a player who logs out and back in between two ticks is shown the bar again")
    void aQuickRejoinIsShownTheBarAgain() {
        hit(Players.ALICE, Players.BOB);
        bars.tick();
        shownTo(alice);

        Player aliceAgain = player(Players.ALICE, "Alice");
        Mockito.when(server.getPlayer(Players.ALICE)).thenReturn(aliceAgain);
        Mockito.doReturn(List.of(aliceAgain, bob, carl)).when(server).getOnlinePlayers();
        bars.tick();

        Assertions.assertThat(plain(shownTo(aliceAgain).name()))
                .as("the server shows a bar to a connection, and the new one was never shown the old bar")
                .contains("Bob");
    }

    @Test
    @DisplayName("a player duelling sees the duel bar, not the fight bar")
    void aDuelShowsTheDuelBar() {
        duelBetween();
        hit(Players.ALICE, Players.BOB);

        bars.tick();

        BossBar bar = shownTo(alice);
        Assertions.assertThat(plain(bar.name())).contains("DUEL").contains("Bob");
        Assertions.assertThat(bar.color()).isEqualTo(BossBar.Color.RED);
    }

    @Test
    @DisplayName("the tick after the fight is gone the bar is hidden and FIGHT OVER flashes once")
    void aFightEndFlashes() {
        hit(Players.ALICE, Players.BOB);
        bars.tick();
        BossBar bar = shownTo(alice);

        fights.removeFight(openFightOf(Players.ALICE));
        bars.tick();
        bars.tick();

        Mockito.verify(alice).hideBossBar(bar);
        Assertions.assertThat(flashed).containsExactlyInAnyOrder("FIGHT OVER", "FIGHT OVER");
    }

    @Test
    @DisplayName("the tick after a duel runs out DUEL OVER flashes once to each duellist")
    void aDuelEndFlashes() {
        duelBetween();
        bars.tick();

        duelClock.addAndGet(301_000L);
        duels.tick();
        bars.tick();
        bars.tick();

        Assertions.assertThat(flashed).hasSize(2).allSatisfy(line -> Assertions.assertThat(line).startsWith("DUEL OVER"));
    }

    @Test
    @DisplayName("an interrupted duel flashes only DUEL INTERRUPTED")
    void anInterruptedDuelFlashesOnlyItsOwnLine() {
        duelBetween();
        bars.tick();

        duels.judged(Players.CARL, Players.BOB, false);
        bars.tick();
        bars.tick();

        Assertions.assertThat(flashed).isNotEmpty().allSatisfy(line -> Assertions.assertThat(line).startsWith("DUEL INTERRUPTED"));
    }

    @Test
    @DisplayName("an opponent who logs out still holds the fight: the bar stays, naming them, and nothing flashes")
    void anOpponentWhoLeftStillHoldsTheFight() {
        hit(Players.ALICE, Players.BOB);
        bars.tick();
        OfflinePlayer gone = Mockito.mock(OfflinePlayer.class);
        Mockito.when(gone.getName()).thenReturn("Bob");
        Mockito.when(server.getOfflinePlayer(Players.BOB)).thenReturn(gone);
        Mockito.when(server.getPlayer(Players.BOB)).thenReturn(null);
        Mockito.doReturn(List.of(alice, carl)).when(server).getOnlinePlayers();

        bars.tick();

        Mockito.verify(alice, Mockito.never()).hideBossBar(ArgumentMatchers.any(BossBar.class));
        Assertions.assertThat(plain(shownTo(alice).name())).contains("Bob");
        Assertions.assertThat(flashed).isEmpty();
    }

    @Test
    @DisplayName("a duel interrupted before its bar showed leaves no mark to swallow the end of the next")
    void anInterruptionTheBarNeverSawLeavesNoMark() {
        duelBetween();
        duels.judged(Players.CARL, Players.BOB, false);
        bars.tick();
        flashed.clear();

        duelClock.addAndGet(60_000L);
        duelBetween();
        bars.tick();
        duelClock.addAndGet(301_000L);
        duels.tick();
        bars.tick();

        Assertions.assertThat(flashed).hasSize(2).allSatisfy(line -> Assertions.assertThat(line).startsWith("DUEL OVER"));
    }

    @Test
    @DisplayName("with fight-bar off nothing is shown and nothing flashes")
    void switchedOff() {
        fightBar = false;
        hit(Players.ALICE, Players.BOB);

        bars.tick();
        fights.removeFight(openFightOf(Players.ALICE));
        bars.tick();

        Mockito.verify(alice, Mockito.never()).showBossBar(ArgumentMatchers.any(BossBar.class));
        Assertions.assertThat(flashed).isEmpty();
    }

    @Test
    @DisplayName("hideAll takes every bar down")
    void hideAllTakesTheBarsDown() {
        hit(Players.ALICE, Players.BOB);
        bars.tick();
        BossBar bar = shownTo(alice);

        bars.hideAll();

        Mockito.verify(alice).hideBossBar(bar);
    }

    @Test
    @DisplayName("a player told they may step in sees whom they may defend and how long they have, and a flash when it is too late")
    void aToldBystanderSeesTheirChance() {
        long at = livedHit(Players.BOB, Players.CARL, false);
        tell(Players.BOB, Players.CARL, Players.ALICE);

        fightClock.set(at + 5_000L);
        bars.tick();
        BossBar bar = shownTo(alice);
        Assertions.assertThat(plain(bar.name())).contains("DEFEND").contains("Carl from Bob").contains("25s");
        Assertions.assertThat(bar.color()).isEqualTo(BossBar.Color.GREEN);

        fightClock.set(at + 31_000L);
        bars.tick();
        Mockito.verify(alice).hideBossBar(bar);
        Assertions.assertThat(flashed).anyMatch(line -> line.contains("TOO LATE TO DEFEND Carl"));
    }

    @Test
    @DisplayName("once the attacker kills the one they attacked, the bar counts down the grace, and then it is too late")
    void theBarCountsDownTheGrace() {
        livedHit(Players.BOB, Players.CARL, false);
        tell(Players.BOB, Players.CARL, Players.ALICE);
        long death = livedHit(Players.BOB, Players.CARL, true);

        fightClock.set(death + 4_000L);
        bars.tick();
        BossBar bar = shownTo(alice);
        Assertions.assertThat(plain(bar.name())).contains("Carl died").contains("stop Bob").contains("6s");

        fightClock.set(death + 11_000L);
        bars.tick();
        Mockito.verify(alice).hideBossBar(bar);
        Assertions.assertThat(flashed).anyMatch(line -> line.contains("TOO LATE TO DEFEND Carl"));
    }

    @Test
    @DisplayName("a bystander who steps in sees the fight bar in its place, and nothing says it was too late")
    void steppingInTurnsItIntoAFight() {
        long at = livedHit(Players.BOB, Players.CARL, false);
        tell(Players.BOB, Players.CARL, Players.ALICE);
        fightClock.set(at + 2_000L);
        bars.tick();
        BossBar bar = shownTo(alice);

        long struck = livedHit(Players.ALICE, Players.BOB, false);
        fightClock.set(struck);
        bars.tick();

        Assertions.assertThat(plain(bar.name())).contains("IN A FIGHT").contains("Bob");
        Assertions.assertThat(flashed).noneMatch(line -> line.contains("TOO LATE"));
    }

    @Test
    @DisplayName("a bystander who kills the attacker between two ticks is told nothing was too late")
    void steppingInWithOneBlowIsNotTooLate() {
        long at = livedHit(Players.BOB, Players.CARL, false);
        tell(Players.BOB, Players.CARL, Players.ALICE);
        fightClock.set(at + 2_000L);
        bars.tick();
        BossBar bar = shownTo(alice);

        long killed = livedHit(Players.ALICE, Players.BOB, true);
        fightClock.set(killed + 1_000L);
        bars.tick();

        Mockito.verify(alice).hideBossBar(bar);
        Assertions.assertThat(flashed).noneMatch(line -> line.contains("TOO LATE"));
    }

    @Test
    @DisplayName("through the death as it happens: Bob kills Carl, whom nobody else fought; Alice sees the grace, and Bob no fight with the dead")
    void theGraceOutlivesTheDeath() {
        livedHit(Players.BOB, Players.CARL, false);
        tell(Players.BOB, Players.CARL, Players.ALICE);
        long death = livedHit(Players.BOB, Players.CARL, false);
        fights.fights().stream().map(FightDtoImp.class::cast).forEach(fight -> fight.lifeEnded(Players.CARL, 0, death));
        FightDto closed = FightRouting.closeOrCreateFallbackFight(fights, () -> new FightLimits(WINDOW_MS, 100.0D), Players.CARL);
        KillingBlows.stamp(closed, Players.CARL, AttributionRule.DEFAULT, TimestampDto.of(death));
        FightRouting.carryOn(fights, closed, Players.CARL, AttributionRule.DEFAULT);

        fightClock.set(death + 3_000L);
        bars.tick();

        Assertions.assertThat(plain(shownTo(alice).name())).contains("Carl died").contains("stop Bob");
        Mockito.verify(bob, Mockito.never()).showBossBar(ArgumentMatchers.any(BossBar.class));
    }

    @Test
    @DisplayName("a bystander told a wolf is attacking somebody sees the wolf named as its owner's")
    void aPetIsNamedAsItsOwners() {
        UUID wolf = Players.named("wolf");
        Entity wolfEntity = Mockito.mock(Entity.class);
        Mockito.when(wolfEntity.getName()).thenReturn("Wolf");
        Mockito.when(server.getEntity(wolf)).thenReturn(wolfEntity);
        WeaponAttackDto bite = WeaponAttackDto.of(TimestampDto.now(), wolf, Players.CARL, WHERE, true, 2.0D, false, new byte[0]);
        ((RecordedAttack) bite).answers(Players.BOB, Players.CARL, Lawfulness.CRIME);
        ((RecordedAttack) bite).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> new FightLimits(WINDOW_MS, 100.0D), bite, FirstExchangeObserver.NONE, _ -> 0);
        openFightOf(Players.CARL).addStepInNotice(new StepInNotice(wolf, Players.CARL, Players.ALICE, 0L,
                Optional.of(new StepInNotice.Lives(0, 0, 0))));

        fightClock.set(bite.timestamp().toEpochMilliUtc() + 5_000L);
        bars.tick();

        Assertions.assertThat(plain(shownTo(alice).name())).contains("Carl from Bob's Wolf");

        Mockito.when(server.getEntity(wolf)).thenReturn(null);
        fightClock.set(bite.timestamp().toEpochMilliUtc() + 6_000L);
        bars.tick();
        Assertions.assertThat(plain(shownTo(alice).name())).as("the wolf gone from the world").contains("Carl from Bob ·");
    }

    /** A hit of the first lives of both, as the recorder writes it, and when it landed as a hit's time is kept. */
    private long livedHit(UUID attacker, UUID victim, boolean lethal) {
        WeaponAttackDto hit = WeaponAttackDto.of(TimestampDto.now(), attacker, victim, WHERE, true, 4.0D, lethal, new byte[0]);
        ((RecordedAttack) hit).answers(attacker, victim, Lawfulness.CRIME);
        ((RecordedAttack) hit).inLives(0, 0);
        FightRouting.recordDamage(fights, () -> new FightLimits(WINDOW_MS, 100.0D), hit, FirstExchangeObserver.NONE, _ -> 0);
        return hit.timestamp().toEpochMilliUtc();
    }

    private void tell(UUID attacker, UUID victim, UUID bystander) {
        openFightOf(attacker).addStepInNotice(new StepInNotice(attacker, victim, bystander, 0L,
                Optional.of(new StepInNotice.Lives(0, 0, 0))));
    }

    private BossBar shownTo(Player player) {
        ArgumentCaptor<BossBar> captor = ArgumentCaptor.forClass(BossBar.class);
        Mockito.verify(player).showBossBar(captor.capture());
        return captor.getValue();
    }

    private FightDtoImp openFightOf(UUID player) {
        return FightRouting.findOpenFightForParticipant(fights, () -> new FightLimits(WINDOW_MS, 100.0D), player).orElseThrow();
    }

    private void hit(UUID attacker, UUID victim) {
        FightRouting.recordDamage(fights, () -> new FightLimits(WINDOW_MS, 100.0D),
                WeaponAttackDto.of(TimestampDto.now(), attacker, victim, WHERE, true, 4.0D, false, new byte[0]),
                FirstExchangeObserver.NONE, _ -> 0);
    }

    private void duelBetween() {
        duels.challenge(alice, bob);
        duels.accept(bob, alice);
        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isTrue();
    }

    private static Player player(UUID id, String name) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.getName()).thenReturn(name);
        Mockito.when(player.isOnline()).thenReturn(true);
        return player;
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static InvestigationLifecycleSettings lifecycle(boolean fightBar) {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, true, 10, 5, 1.0D, 10, fightBar);
    }
}
