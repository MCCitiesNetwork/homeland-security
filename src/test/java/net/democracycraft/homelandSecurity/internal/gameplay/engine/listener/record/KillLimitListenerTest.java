package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerKilledEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRule;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CrimeScope;
import net.democracycraft.homelandSecurity.internal.gameplay.record.KillLimitManager;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerFishEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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

    private final World world = mock(World.class);
    private final Player alice = player(ALICE);
    private final Player bob = player(BOB);
    private final Player carl = player(CARL);

    private KillLimitManager manager;
    private HomelandSecurity plugin;
    private KillLimitListener listener;

    /** Whether killing somebody here is a crime at all. */
    private boolean crime = true;

    @BeforeEach
    void setUp() {
        when(world.getUID()).thenReturn(OVERWORLD);
        manager = mock(KillLimitManager.class);
        plugin = mock(HomelandSecurity.class);
        when(plugin.getKillLimitManager()).thenReturn(manager);
        when(plugin.getCrimeScope()).thenReturn(new CrimeScope(_ -> true, _ -> false, (_, _) -> false, _ -> crime));
        listener = new KillLimitListener(plugin);
    }

    @Test
    @DisplayName("everyone the death names has the kill counted")
    void aKillCountsForEveryoneNamed() {
        FightDto brawl = fight().meleeFor(CARL, BOB, 10.0).meleeFor(ALICE, BOB, 5.0).killFor(ALICE, BOB, 5.0).build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice, carl), brawl, RULE));

        verify(manager).recordKill(alice, BOB, "bob");
        verify(manager).recordKill(carl, BOB, "bob");
    }

    @Test
    @DisplayName("one of them defending does not clear the rest, nor the rest convict them")
    void eachIsJudgedOnTheirOwn() {
        // BOB started on CARL. ALICE then started on BOB. Both did their share of killing him.
        FightDto brawl = fight()
                .meleeFor(BOB, CARL, 4.0)
                .meleeFor(CARL, BOB, 10.0)
                .meleeFor(ALICE, BOB, 5.0)
                .killFor(ALICE, BOB, 5.0)
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice, carl), brawl, RULE));

        verify(manager).recordKill(alice, BOB, "bob");
        verify(manager, never()).recordKill(eq(carl), any(), any());
    }

    @Test
    @DisplayName("launching somebody to their death counts as a kill")
    void aLaunchIsAKill() {
        FightDto launch = fight().pull(ALICE, BOB).hazardKill(ALICE, BOB, Hazard.FALL, 18.0).build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), launch, RULE));

        verify(manager).recordKill(alice, BOB, "bob");
    }

    @Test
    @DisplayName("launching somebody who attacked you first is defending yourself")
    void launchingYourAttackerIsDefence() {
        FightDto launch = fight()
                .melee(BOB, ALICE)
                .pull(ALICE, BOB)
                .hazardKill(ALICE, BOB, Hazard.FALL, 18.0)
                .build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, alice, List.of(alice), launch, RULE));

        verify(manager, never()).recordKill(any(), any(), any());
    }

    @Test
    void aDeathNobodyAnswersForCountsForNobody() {
        FightDto brawl = fight().melee(ALICE, BOB).fall(BOB, 18.0).build();

        listener.onPlayerKilled(new PlayerKilledEvent(bob, null, List.of(), brawl, RULE));

        verify(manager, never()).recordKill(any(), any(), any());
    }

    @Test
    @DisplayName("a blocked player's fishing rod pulls nobody")
    void aBlockedPlayerCannotPullTheirVictim() {
        when(manager.isPairBlocked(ALICE, BOB)).thenReturn(true);
        PlayerFishEvent pull = pull(alice, bob);

        listener.onFish(pull);

        verify(pull).setCancelled(true);
    }

    @Test
    @DisplayName("a blocked player's wind charge throws nobody")
    void aBlockedPlayerCannotBlastTheirVictim() {
        when(manager.isTotalBlocked(ALICE)).thenReturn(true);
        EntityKnockbackByEntityEvent blast = blast(alice, bob);

        listener.onBlast(blast);

        verify(blast).setCancelled(true);
    }

    @Test
    @DisplayName("somebody the limit has not blocked fishes as they always could")
    void anUnblockedPlayerIsLeftAlone() {
        PlayerFishEvent pull = pull(alice, bob);
        EntityKnockbackByEntityEvent blast = blast(alice, bob);

        listener.onFish(pull);
        listener.onBlast(blast);

        verify(pull, never()).setCancelled(anyBoolean());
        verify(blast, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("where killing is not a crime, nothing is blocked")
    void nothingIsBlockedWhereKillingIsNotACrime() {
        when(manager.isPairBlocked(ALICE, BOB)).thenReturn(true);
        crime = false;
        PlayerFishEvent pull = pull(alice, bob);

        listener.onFish(pull);

        verify(pull, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("reeling in a fish, or launching yourself, is nobody's business")
    void onlyAPlayerOnTheHookIsBlocked() {
        when(manager.isPairBlocked(any(), any())).thenReturn(true);
        when(manager.isTotalBlocked(any())).thenReturn(true);
        PlayerFishEvent fish = mock(PlayerFishEvent.class);
        when(fish.getState()).thenReturn(PlayerFishEvent.State.CAUGHT_FISH);
        when(fish.getPlayer()).thenReturn(alice);
        EntityKnockbackByEntityEvent ownBlast = blast(alice, alice);

        listener.onFish(fish);
        listener.onBlast(ownBlast);

        verify(fish, never()).setCancelled(anyBoolean());
        verify(ownBlast, never()).setCancelled(anyBoolean());
    }

    private static PlayerFishEvent pull(Player fisher, Player caught) {
        PlayerFishEvent event = mock(PlayerFishEvent.class);
        when(event.getState()).thenReturn(PlayerFishEvent.State.CAUGHT_ENTITY);
        when(event.getPlayer()).thenReturn(fisher);
        when(event.getCaught()).thenReturn(caught);
        return event;
    }

    private static EntityKnockbackByEntityEvent blast(Player thrower, Player victim) {
        EntityKnockbackByEntityEvent event = mock(EntityKnockbackByEntityEvent.class);
        when(event.getCause()).thenReturn(EntityKnockbackEvent.Cause.EXPLOSION);
        when(event.getHitBy()).thenReturn(thrower);
        when(event.getEntity()).thenReturn(victim);
        return event;
    }

    private Player player(UUID id) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getLocation()).thenReturn(new Location(world, 1.0D, 64.0D, 1.0D));
        String name = id.equals(ALICE) ? "alice" : id.equals(BOB) ? "bob" : "carl";
        when(player.getName()).thenReturn(name);
        return player;
    }
}
