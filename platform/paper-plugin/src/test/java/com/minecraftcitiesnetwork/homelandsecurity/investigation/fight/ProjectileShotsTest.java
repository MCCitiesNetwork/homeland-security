package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ItemBytes;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentRule;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrownPotion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The shots in flight: what is kept, what each reader sees, and when a shot is forgotten. */
class ProjectileShotsTest {

    private static final long FIRED_AT = 4_321L;

    private final World world = world();
    /** Each time a stretch of flight was handed to the worker, which is never run here. */
    private final List<Runnable> judged = new ArrayList<>();
    private final ProjectileShots shots = new ProjectileShots(
            new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), judged::add), () -> true);

    @Test
    @DisplayName("a projectile nothing saw launched has no shot to read")
    void anUntrackedProjectileHasNoShot() {
        Assertions.assertThat(shots.getShotMeta(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("a dispenser's arrow is still remembered, as nobody's, so a hit it lands keeps what was fired")
    void aDispensersArrowIsKept() {
        Arrow arrow = launch(Arrow.class, Optional.empty());

        shots.sampleInFlight(FIRED_AT + 2L);

        Assertions.assertThat(judged).as("nobody to credit a miss to").isEmpty();
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).as("not dropped for having nobody behind it").isPresent();
    }

    @Test
    @DisplayName("an arrow's flight is judged a stretch at a time against its archer")
    void anArrowsFlightIsJudged() {
        Arrow arrow = launch(Arrow.class, Optional.of(Players.ALICE));
        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));

        shots.sampleInFlight(FIRED_AT + 1L);

        Assertions.assertThat(judged).hasSize(1);
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).as("still in flight").isPresent();
    }

    @Test
    @DisplayName("an arrow still flying after the longest flight there is, or gone, is forgotten")
    void aShotThatNeverLandsIsForgotten() {
        Arrow tooLong = launch(Arrow.class, Optional.of(Players.ALICE));
        Arrow gone = launch(Arrow.class, Optional.of(Players.ALICE));
        Mockito.when(gone.isValid()).thenReturn(false);

        shots.sampleInFlight(FIRED_AT + ProjectileShots.MAX_FLIGHT_TICKS);
        Assertions.assertThat(shots.getShotMeta(tooLong.getUniqueId())).as("not yet").isPresent();
        Assertions.assertThat(shots.getShotMeta(gone.getUniqueId())).isEmpty();

        shots.sampleInFlight(FIRED_AT + ProjectileShots.MAX_FLIGHT_TICKS + 1L);
        Assertions.assertThat(shots.getShotMeta(tooLong.getUniqueId())).isEmpty();
    }

    @Test
    @DisplayName("an arrow Carl deflected is forgotten: its flight back is no miss of Alice's, and its hit reads no shot of hers")
    void aDeflectedArrowIsForgotten() {
        Arrow arrow = launch(Arrow.class, Optional.of(Players.ALICE));
        Mockito.when(arrow.getOwnerUniqueId()).thenReturn(Players.CARL);
        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));

        shots.sampleInFlight(FIRED_AT + 2L);

        Assertions.assertThat(judged).as("no stretch of its flight is judged against Alice").isEmpty();
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).isEmpty();
    }

    @Test
    @DisplayName("an arrow deflected just before it lands is forgotten too, and its last stretch is not judged against Alice")
    void anArrowDeflectedBeforeItLandsIsForgotten() {
        Arrow arrow = launch(Arrow.class, Optional.of(Players.ALICE));
        Mockito.when(arrow.getOwnerUniqueId()).thenReturn(Players.CARL);

        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));
        shots.landed(arrow, Optional.empty(), FIRED_AT + 2L);

        Assertions.assertThat(judged).isEmpty();
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).isEmpty();
    }

    @Test
    @DisplayName("a deflected arrow that lands on somebody is forgotten as well, so its hit reads no shot of Alice's")
    void aDeflectedArrowLandingOnSomebodyIsForgotten() {
        Arrow arrow = launch(Arrow.class, Optional.of(Players.ALICE));
        Mockito.when(arrow.getOwnerUniqueId()).thenReturn(Players.CARL);

        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));
        shots.landed(arrow, Optional.of(carl()), FIRED_AT + 2L);

        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).isEmpty();
    }

    @Test
    @DisplayName("an arrow whose archer logged out is still hers: the owner's id outlives the logout")
    void aLoggedOutArchersArrowIsStillHers() {
        Arrow arrow = launch(Arrow.class, Optional.of(Players.ALICE));
        Mockito.when(arrow.getShooter()).thenReturn(null);
        Mockito.when(arrow.getOwnerUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));

        shots.sampleInFlight(FIRED_AT + 2L);

        Assertions.assertThat(judged).as("its flight is still judged against her").isNotEmpty();
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId()))
                .hasValueSatisfying(shot -> Assertions.assertThat(shot.attackerId()).contains(Players.ALICE));
    }

    @Test
    @DisplayName("an arrow that lands on a block has its last stretch judged and is forgotten")
    void anArrowLandingOnABlockIsForgotten() {
        Arrow arrow = launch(Arrow.class, Optional.of(Players.ALICE));

        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));
        shots.landed(arrow, Optional.empty(), FIRED_AT + 2L);

        Assertions.assertThat(judged).hasSize(1);
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).isEmpty();
    }

    @Test
    @DisplayName("an arrow that lands on somebody is kept for the recorder, which reads it from the damage")
    void anArrowLandingOnSomebodyIsKept() {
        Arrow arrow = launch(Arrow.class, Optional.of(Players.ALICE));

        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));
        shots.landed(arrow, Optional.of(carl()), FIRED_AT + 2L);

        Assertions.assertThat(judged).as("a hit is no miss").isEmpty();
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).isPresent();
        shots.consumeShotMeta(arrow.getUniqueId());
        Assertions.assertThat(shots.getShotMeta(arrow.getUniqueId())).as("once the recorder has it").isEmpty();
    }

    @Test
    @DisplayName("a potion that bursts on the floor keeps its shot for the damage it does on the same tick")
    void aPotionKeepsItsShotPastLanding() {
        ThrownPotion potion = launch(ThrownPotion.class, Optional.of(Players.ALICE));

        Mockito.when(potion.getLocation()).thenReturn(new Location(world, 0.0D, 65.0D, 5.0D));
        shots.landed(potion, Optional.empty(), FIRED_AT + 2L);

        Assertions.assertThat(shots.getShotMeta(potion.getUniqueId())).isPresent();
        Mockito.when(potion.isValid()).thenReturn(false);
        shots.sampleInFlight(FIRED_AT + 3L);
        Assertions.assertThat(shots.getShotMeta(potion.getUniqueId())).as("the next sweep forgets it").isEmpty();
    }

    @Test
    @DisplayName("only a potion and a rocket hurt after landing")
    void whatHurtsAfterLanding() {
        Assertions.assertThat(ProjectileShots.hurtsAfterLanding(Mockito.mock(ThrownPotion.class))).isTrue();
        Assertions.assertThat(ProjectileShots.hurtsAfterLanding(Mockito.mock(Firework.class))).isTrue();
        Assertions.assertThat(ProjectileShots.hurtsAfterLanding(Mockito.mock(Arrow.class))).isFalse();
    }

    @Test
    @DisplayName("the shots in flight are the main thread's alone: asked from any other, it refuses")
    void anotherThreadIsRefused() {
        ProjectileShots offTheMainThread = new ProjectileShots(
                new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), Runnable::run), () -> false);
        UUID arrow = UUID.randomUUID();

        Assertions.assertThatThrownBy(() -> offTheMainThread.getShotMeta(arrow)).isInstanceOf(IllegalStateException.class);
    }

    /** A projectile fired from the origin at {@link #FIRED_AT}, by {@code archer} or by nobody. */
    private <T extends Projectile> T launch(Class<T> kind, Optional<UUID> archer) {
        T projectile = Mockito.mock(kind);
        Mockito.when(projectile.getUniqueId()).thenReturn(UUID.randomUUID());
        Location origin = new Location(world, 0.0D, 65.0D, 0.0D);
        Mockito.when(projectile.getLocation()).thenReturn(origin);
        Mockito.when(projectile.isValid()).thenReturn(true);
        shots.launched(projectile, new ProjectileShots.ShotMeta(archer, archer, ItemBytes.none(), ItemBytes.none(),
                LocationDto.of(origin), 0.0F, 0.0F, FIRED_AT));
        return projectile;
    }

    private static Player carl() {
        Player carl = Mockito.mock(Player.class);
        Mockito.when(carl.getUniqueId()).thenReturn(Players.CARL);
        return carl;
    }

    private static World world() {
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        return world;
    }
}
