package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillCredit;

import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PlayerKilledEvent;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CrimeScope;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerFishEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * What the kill limit counts, and what it stops.
 * <p>
 * It counted one killer, picked by the server. It now counts for everyone the death names, each
 * judged on their own - and it stops a blocked player launching their victim, which is killing them
 * by another road.
 */
class KillLimitListenerTest {

    private static final AttributionRule RULE = AttributionRule.DEFAULT;
    private static final UUID REX = UUID.nameUUIDFromBytes("rex".getBytes(StandardCharsets.UTF_8));

    private final World world = Mockito.mock(World.class);
    private final Player alice = player(Players.ALICE);
    private final Player bob = player(Players.BOB);
    private final Player carl = player(Players.CARL);

    private KillLimitManager manager;
    private HomelandSecurity plugin;
    private KillLimitListener listener;

    /** Whether killing somebody here is a crime at all. */
    private boolean crime = true;

    @BeforeEach
    void setUp() {
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        manager = Mockito.mock(KillLimitManager.class);
        plugin = Plugins.mock();
        Mockito.when(plugin.killLimitManager()).thenReturn(manager);
        Mockito.when(plugin.crimeScope()).thenReturn(new CrimeScope(_ -> true, _ -> false, (_, _) -> false, _ -> crime));
        listener = new KillLimitListener(plugin, plugin::crimeScope, plugin::killLimitManager);
    }

    @Test
    @DisplayName("everyone the death names has the kill counted")
    void aKillCountsForEveryoneNamed() {
        FightDto brawl = Fights.fight().meleeFor(Players.CARL, Players.BOB, 10.0).meleeFor(Players.ALICE, Players.BOB, 5.0)
                .killFor(Players.ALICE, Players.BOB, 5.0).build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice, carl), brawl, RULE));

        Mockito.verify(manager).recordKill(alice, Players.BOB, "bob");
        Mockito.verify(manager).recordKill(carl, Players.BOB, "bob");
    }

    @Test
    @DisplayName("one of them defending does not clear the rest, nor the rest convict them")
    void eachIsJudgedOnTheirOwn() {
        // BOB started on CARL. ALICE then started on BOB. Both did their share of killing him.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.BOB, Players.CARL, 4.0)
                .meleeFor(Players.CARL, Players.BOB, 10.0)
                .meleeFor(Players.ALICE, Players.BOB, 5.0)
                .killFor(Players.ALICE, Players.BOB, 5.0)
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice, carl), brawl, RULE));

        Mockito.verify(manager).recordKill(alice, Players.BOB, "bob");
        Mockito.verify(manager, Mockito.never()).recordKill(ArgumentMatchers.eq(carl), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("launching somebody to their death counts as a kill")
    void aLaunchIsAKill() {
        FightDto launch = Fights.fight().pull(Players.ALICE, Players.BOB).hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0).build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), launch, RULE));

        Mockito.verify(manager).recordKill(alice, Players.BOB, "bob");
    }

    @Test
    @DisplayName("launching somebody who attacked you first is defending yourself")
    void launchingYourAttackerIsDefence() {
        FightDto launch = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .pull(Players.ALICE, Players.BOB)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0)
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), launch, RULE));

        Mockito.verify(manager, Mockito.never()).recordKill(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("a burn Alice lit hitting back, finishing Bob after he killed her, is no kill against her: she was defending")
    void harmLeftBehindByADefenderCountsNothing() {
        FightDto burned = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .kill(Players.BOB, Players.ALICE)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), burned, RULE));

        Mockito.verify(manager, Mockito.never()).recordKill(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("Alice's burn left behind is most of the harm and Carl lands the last blow: it counts for Carl, not for Alice, who was defending")
    void aShareLeftBehindByADefenderCountsNothing() {
        FightDto burned = Fights.fight()
                .meleeFor(Players.BOB, Players.ALICE, 2.0)
                .meleeFor(Players.ALICE, Players.BOB, 2.0)
                .kill(Players.BOB, Players.ALICE)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 4.0).ofAnEarlierLife()
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 4.0).ofAnEarlierLife()
                .killFor(Players.CARL, Players.BOB, 1.0)
                .build();
        Assertions.assertThat(KillCredit.read(burned, Players.BOB, RULE)).hasValueSatisfying(credit ->
                Assertions.assertThat(credit.killers()).as("the credit names both").containsExactlyInAnyOrder(Players.ALICE, Players.CARL));

        listener.onPlayerKilled(new PlayerKilledEvent(bob, carl, List.of(alice, carl), burned, RULE));

        Mockito.verify(manager).recordKill(carl, Players.BOB, "bob");
        Mockito.verify(manager, Mockito.never()).recordKill(ArgumentMatchers.eq(alice), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("a burn Alice lit opening on Bob, finishing him after he killed her, is still her kill")
    void harmLeftBehindByAnAttackerStillCounts() {
        FightDto burned = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .kill(Players.BOB, Players.ALICE)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), burned, RULE));

        Mockito.verify(manager).recordKill(alice, Players.BOB, "bob");
    }

    @Test
    @DisplayName("Bob opened on Alice, killed her and struck her wolf; Alice, back at once, kills him: one exchange he opened, no kill of hers")
    void aPetsFightCarriesTheExchangeIntoTheOwnersNextLife() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .hitOnPet(Players.BOB, REX, Players.ALICE).whileItsOwnerIsDead()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), fight, RULE));

        Mockito.verify(manager, Mockito.never()).recordKill(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("the same, Alice back only after a lull longer than the window and striking first: it is her kill")
    void afterALullTheOwnersNextLifeIsAnExchangeOfItsOwn() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .hitOnPet(Players.BOB, REX, Players.ALICE).whileItsOwnerIsDead()
                .pause(40)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), fight, RULE));

        Mockito.verify(manager).recordKill(alice, Players.BOB, "bob");
    }

    @Test
    void aDeathNobodyAnswersForCountsForNobody() {
        FightDto brawl = Fights.fight().melee(Players.ALICE, Players.BOB).fall(Players.BOB, 18.0).build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, List.of(), brawl, RULE));

        Mockito.verify(manager, Mockito.never()).recordKill(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("a blocked player's fishing rod pulls nobody")
    void aBlockedPlayerCannotPullTheirVictim() {
        Mockito.when(manager.isPairBlocked(Players.ALICE, Players.BOB)).thenReturn(true);
        PlayerFishEvent pull = pull(alice, bob);

        listener.onFish(pull);

        Mockito.verify(pull).setCancelled(true);
    }

    @Test
    @DisplayName("a blocked player's wind charge throws nobody")
    void aBlockedPlayerCannotBlastTheirVictim() {
        Mockito.when(manager.isTotalBlocked(Players.ALICE)).thenReturn(true);
        EntityKnockbackByEntityEvent blast = blast(alice, bob);

        listener.onBlast(blast);

        Mockito.verify(blast).setCancelled(true);
    }

    @Test
    @DisplayName("somebody the limit has not blocked fishes as they always could")
    void anUnblockedPlayerIsLeftAlone() {
        PlayerFishEvent pull = pull(alice, bob);
        EntityKnockbackByEntityEvent blast = blast(alice, bob);

        listener.onFish(pull);
        listener.onBlast(blast);

        Mockito.verify(pull, Mockito.never()).setCancelled(ArgumentMatchers.anyBoolean());
        Mockito.verify(blast, Mockito.never()).setCancelled(ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("where killing is not a crime, nothing is blocked")
    void nothingIsBlockedWhereKillingIsNotACrime() {
        Mockito.when(manager.isPairBlocked(Players.ALICE, Players.BOB)).thenReturn(true);
        crime = false;
        PlayerFishEvent pull = pull(alice, bob);

        listener.onFish(pull);

        Mockito.verify(pull, Mockito.never()).setCancelled(ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("reeling in a fish, or launching yourself, is nobody's business")
    void onlyAPlayerOnTheHookIsBlocked() {
        Mockito.when(manager.isPairBlocked(ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(true);
        Mockito.when(manager.isTotalBlocked(ArgumentMatchers.any())).thenReturn(true);
        PlayerFishEvent fish = Mockito.mock(PlayerFishEvent.class);
        Mockito.when(fish.getState()).thenReturn(PlayerFishEvent.State.CAUGHT_FISH);
        Mockito.when(fish.getPlayer()).thenReturn(alice);
        EntityKnockbackByEntityEvent ownBlast = blast(alice, alice);

        listener.onFish(fish);
        listener.onBlast(ownBlast);

        Mockito.verify(fish, Mockito.never()).setCancelled(ArgumentMatchers.anyBoolean());
        Mockito.verify(ownBlast, Mockito.never()).setCancelled(ArgumentMatchers.anyBoolean());
    }

    private static PlayerFishEvent pull(Player fisher, Player caught) {
        PlayerFishEvent event = Mockito.mock(PlayerFishEvent.class);
        Mockito.when(event.getState()).thenReturn(PlayerFishEvent.State.CAUGHT_ENTITY);
        Mockito.when(event.getPlayer()).thenReturn(fisher);
        Mockito.when(event.getCaught()).thenReturn(caught);
        return event;
    }

    private static EntityKnockbackByEntityEvent blast(Player thrower, Player victim) {
        EntityKnockbackByEntityEvent event = Mockito.mock(EntityKnockbackByEntityEvent.class);
        Mockito.when(event.getCause()).thenReturn(EntityKnockbackEvent.Cause.EXPLOSION);
        Mockito.when(event.getHitBy()).thenReturn(thrower);
        Mockito.when(event.getEntity()).thenReturn(victim);
        return event;
    }

    private Player player(UUID id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.getLocation()).thenReturn(new Location(world, 1.0D, 64.0D, 1.0D));
        String name = id.equals(Players.ALICE) ? "alice" : id.equals(Players.BOB) ? "bob" : "carl";
        Mockito.when(player.getName()).thenReturn(name);
        return player;
    }
}
