package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PendingWeaponHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import me.deecaad.weaponmechanics.weapon.projectile.weaponprojectile.WeaponProjectile;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileEndEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

class WeaponMechanicsShotListenerTest {

    @Test
    @DisplayName("a missed shot carries the tick it was fired at, not the tick its projectile ended")
    void aMissCarriesTheTickItWasFired() {
        AtomicLong tick = new AtomicLong(100L);
        ShotIntentPipeline pipeline = Mockito.mock(ShotIntentPipeline.class);
        WeaponMechanicsShotListener listener = new WeaponMechanicsShotListener(
                new PendingWeaponHits(() -> true), pipeline, tick::get);

        UUID worldId = UUID.randomUUID();
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(worldId);
        Player shooter = Mockito.mock(Player.class);
        Mockito.when(shooter.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(shooter.isValid()).thenReturn(true);
        Mockito.when(shooter.getEyeLocation()).thenReturn(new Location(world, 0, 1, 0, 10F, 20F));
        WeaponProjectile projectile = Mockito.mock(WeaponProjectile.class);
        Mockito.when(projectile.getShooter()).thenReturn(shooter);
        Mockito.when(projectile.getWorld()).thenReturn(world);
        Mockito.when(projectile.getLocation()).thenReturn(new Vector(0, 1, 0));
        Mockito.when(projectile.getWeaponTitle()).thenReturn("Rifle");
        WeaponShootEvent shoot = Mockito.mock(WeaponShootEvent.class);
        Mockito.when(shoot.getProjectile()).thenReturn(projectile);
        ProjectileEndEvent end = Mockito.mock(ProjectileEndEvent.class);
        Mockito.when(end.getProjectile()).thenReturn(projectile);
        Mockito.when(end.getLocation()).thenReturn(new Location(world, 50, 1, 0));

        listener.onShoot(shoot);
        tick.set(160L);
        listener.onEnd(end);

        ArgumentCaptor<ShotSegment> submitted = ArgumentCaptor.forClass(ShotSegment.class);
        Mockito.verify(pipeline).submit(submitted.capture());
        Assertions.assertThat(submitted.getValue().tick()).isEqualTo(160L);
        Assertions.assertThat(submitted.getValue().details().firedTick()).hasValue(100L);
    }
}
