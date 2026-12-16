package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

/**
 * The listener hands the damage event's values to the recorder, and gives the kill to whoever the
 * recorder says it charged harm to. What is written, and whose it is, is {@link FightRecorder}'s,
 * which {@code HazardRecordingTest} holds.
 */
class DamageRecordListenerTest {

    private final Server server = Mockito.mock(Server.class);
    private final FightRecorder recorder = Mockito.mock(FightRecorder.class);
    private final DamageRecordListener listener = new DamageRecordListener(server, recorder);

    private final Player victim = Mockito.mock(Player.class);
    private final Zombie damager = Mockito.mock(Zombie.class);
    private final DamageSource source = Mockito.mock(DamageSource.class);

    @Test
    @DisplayName("damage no entity dealt goes to the recorder with its victim, its source and its final damage")
    void harmIsHandedOn() {
        listener.onEntityDamage(harmEvent(6.5D));

        Mockito.verify(recorder).recordHarm(victim, source, 6.5D);
        Mockito.verifyNoMoreInteractions(recorder);
    }

    @Test
    @DisplayName("a hit an entity dealt goes to the recorder with its damager, what it carried, what it took, and whether it was Thorns")
    void aHitIsHandedOn() {
        EntityDamageByEntityEvent event = hitEvent(EntityDamageEvent.DamageCause.ENTITY_ATTACK);

        listener.onEntityDamageByEntity(event);

        Mockito.verify(recorder).recordHit(victim, damager, source, 7.0D, 4.0D, false);
        Mockito.verifyNoMoreInteractions(recorder);
    }

    @Test
    @DisplayName("Thorns is said to be Thorns")
    void thornsIsSaid() {
        listener.onEntityDamageByEntity(hitEvent(EntityDamageEvent.DamageCause.THORNS));

        Mockito.verify(recorder).recordHit(victim, damager, source, 7.0D, 4.0D, true);
    }

    @Test
    @DisplayName("a hit an entity dealt is not handed on a second time as plain damage: the server gives that handler it too")
    void aHitIsNotAlsoHarm() {
        listener.onEntityDamage(hitEvent(EntityDamageEvent.DamageCause.ENTITY_ATTACK));

        Mockito.verifyNoInteractions(recorder);
    }

    @Test
    @DisplayName("the kill goes to whoever the recorder says it charged the harm to")
    void theKillGoesToWhoeverTheRecorderCharged() {
        UUID alice = UUID.randomUUID();
        Player credited = Mockito.mock(Player.class);
        Mockito.when(server.getPlayer(alice)).thenReturn(credited);
        Mockito.when(recorder.recordHarm(victim, source, 6.0D)).thenReturn(Optional.of(alice));

        listener.onEntityDamage(harmEvent(6.0D));

        Mockito.verify(victim).setKiller(credited);
    }

    @Test
    @DisplayName("harm the recorder charged to nobody gives nobody the kill")
    void harmChargedToNobodyCreditsNobody() {
        Mockito.when(recorder.recordHarm(victim, source, 6.0D)).thenReturn(Optional.empty());

        listener.onEntityDamage(harmEvent(6.0D));

        Mockito.verify(victim, Mockito.never()).setKiller(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("both handlers read at MONITOR and skip what something cancelled")
    void bothHandlersSkipCancelledDamageAtMonitor() throws NoSuchMethodException {
        EventHandler harm = DamageRecordListener.class.getMethod("onEntityDamage", EntityDamageEvent.class)
                .getAnnotation(EventHandler.class);
        EventHandler hit = DamageRecordListener.class.getMethod("onEntityDamageByEntity", EntityDamageByEntityEvent.class)
                .getAnnotation(EventHandler.class);

        Assertions.assertThat(harm.priority()).isEqualTo(EventPriority.MONITOR);
        Assertions.assertThat(harm.ignoreCancelled()).isTrue();
        Assertions.assertThat(hit.priority()).isEqualTo(EventPriority.MONITOR);
        Assertions.assertThat(hit.ignoreCancelled()).isTrue();
    }

    private EntityDamageEvent harmEvent(double finalDamage) {
        EntityDamageEvent event = Mockito.mock(EntityDamageEvent.class);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getDamageSource()).thenReturn(source);
        Mockito.when(event.getFinalDamage()).thenReturn(finalDamage);
        return event;
    }

    private EntityDamageByEntityEvent hitEvent(EntityDamageEvent.DamageCause cause) {
        EntityDamageByEntityEvent event = Mockito.mock(EntityDamageByEntityEvent.class);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getDamager()).thenReturn(damager);
        Mockito.when(event.getDamageSource()).thenReturn(source);
        Mockito.when(event.getDamage()).thenReturn(7.0D);
        Mockito.when(event.getFinalDamage()).thenReturn(4.0D);
        Mockito.when(event.getCause()).thenReturn(cause);
        return event;
    }
}
