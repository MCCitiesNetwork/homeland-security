package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentRule;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.projectiles.BlockProjectileSource;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What the listener tells the shots in flight of a projectile fired and a projectile landing. */
class ProjectileShotListenerTest {

    private final World world = world();
    /** Each time a stretch of flight was handed to the worker, which is never run here. */
    private final List<Runnable> judged = new ArrayList<>();
    private final ProjectileShots shots = new ProjectileShots(
            new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), judged::add), () -> true);
    private final ProjectileShotListener listener = new ProjectileShotListener(shots, () -> 4_321L);

    @Test
    @DisplayName("a player's arrow is remembered as theirs, from where and when it was fired")
    void aPlayersArrowIsTheirs() {
        Arrow arrow = launch(alice(), Arrow.class);

        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId()))
                .hasValueSatisfying(shot -> {
                    Assertions.assertThat(shot.attackerId()).contains(Players.ALICE);
                    Assertions.assertThat(shot.answering()).as("asked as it is fired, for a hit after she logs out").contains(Players.ALICE);
                    Assertions.assertThat(shot.firedTick()).as("when it was fired, for the life a hit it makes is of").isEqualTo(4_321L);
                    Assertions.assertThat(shot.origin().y()).as("where the arrow left from").isEqualTo(65.0D);
                    Assertions.assertThat(shot.yaw()).as("her aim, not the arrow's").isEqualTo(90.0F);
                });
    }

    @Test
    @DisplayName("a dispenser's arrow is remembered as nobody's")
    void aDispensersArrowIsNobodys() {
        Arrow arrow = launch(Mockito.mock(BlockProjectileSource.class), Arrow.class);

        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId()))
                .hasValueSatisfying(shot -> {
                    Assertions.assertThat(shot.attackerId()).isEmpty();
                    Assertions.assertThat(shot.answering()).isEmpty();
                });
    }

    @Test
    @DisplayName("a landing is handed over as the projectile, the entity it hit, and the tick")
    void aLandingIsHandedOver() {
        ProjectileShots store = Mockito.mock(ProjectileShots.class);
        ProjectileShotListener mapping = new ProjectileShotListener(store, () -> 4_321L);
        Arrow onBlock = Mockito.mock(Arrow.class);
        Arrow onSomebody = Mockito.mock(Arrow.class);

        Player bob = Mockito.mock(Player.class);

        mapping.onProjectileHit(hit(onBlock, Optional.empty()));
        mapping.onProjectileHit(hit(onSomebody, Optional.of(bob)));

        Mockito.verify(store).landed(onBlock, Optional.empty(), 4_321L);
        Mockito.verify(store).landed(onSomebody, Optional.of(bob), 4_321L);
    }

    @Test
    @DisplayName("a hit another plugin cancelled is never handed over: the projectile flies on")
    void aCancelledHitIsNotALanding() throws NoSuchMethodException {
        EventHandler handler = ProjectileShotListener.class.getMethod("onProjectileHit", ProjectileHitEvent.class).getAnnotation(EventHandler.class);

        Assertions.assertThat(handler.ignoreCancelled()).isTrue();
        Assertions.assertThat(handler.priority()).as("after everybody who may cancel it").isEqualTo(EventPriority.MONITOR);
    }

    private ProjectileHitEvent hit(Projectile projectile, Optional<Player> onSomebody) {
        ProjectileHitEvent landed = Mockito.mock(ProjectileHitEvent.class);
        Mockito.when(landed.getEntity()).thenReturn(projectile);
        Mockito.when(landed.getHitEntity()).thenReturn(onSomebody.orElse(null));
        return landed;
    }

    private Player alice() {
        Player alice = Mockito.mock(Player.class);
        Mockito.when(alice.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(alice.getLocation()).thenReturn(new Location(world, 0.0D, 64.0D, 0.0D, 90.0F, 0.0F));
        return alice;
    }

    private <T extends Projectile> T launch(ProjectileSource shooter, Class<T> kind) {
        T projectile = Mockito.mock(kind);
        Mockito.when(projectile.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(projectile.getShooter()).thenReturn(shooter);
        Mockito.when(projectile.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 0.0D));
        Mockito.when(projectile.isValid()).thenReturn(true);
        listener.onProjectileLaunch(new ProjectileLaunchEvent(projectile));
        return projectile;
    }

    private static World world() {
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        return world;
    }
}
