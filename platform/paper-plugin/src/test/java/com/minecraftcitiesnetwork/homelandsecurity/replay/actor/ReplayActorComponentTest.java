package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponentManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayStageComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActorGuidance;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayProjectileShot;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayComponentManagerImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * An actor as a {@link ReplayStageComponent}: registered into a replay's component manager, found
 * again by what it is, and shown and hidden through the generic calls rather than through the
 * replay's own precise ones.
 * <p>
 * This is the join and leave path of every replay without choreography of its own, so what it
 * really checks is that a viewer who joins gets the actors and a viewer who leaves stops getting
 * them - without the manager knowing anything about actors.
 */
class ReplayActorComponentTest {

    /**
     * A stand-in actor. The production {@code ReplayActorImp} cannot be built here: its body is a
     * packet NPC, which needs a live PacketEvents API and an NPC manager, and neither exists
     * without a server. Nothing under test reads anything an actor computes - the manager only
     * indexes it and forwards {@code showTo}, {@code hideFrom} and {@code destroy} - so a recorder
     * of those three is the honest fixture, and it keeps its viewer set the way the real one does.
     */
    private static final class RecordingActor implements ReplayActor {

        private final UUID componentUniqueIdentifier = UUID.randomUUID();

        private final UUID actorUniqueIdentifier = UUID.randomUUID();

        private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();

        private boolean destroyed;

        @Override
        public @NotNull UUID uniqueIdentifier() {
            return componentUniqueIdentifier;
        }

        @Override
        public void showTo(@NotNull Player viewer) {
            viewers.add(viewer.getUniqueId());
        }

        @Override
        public void hideFrom(@NotNull Player viewer) {
            viewers.remove(viewer.getUniqueId());
        }

        @Override
        public @NotNull Collection<UUID> viewers() {
            return viewers;
        }

        @Override
        public void destroy() {
            viewers.clear();
            destroyed = true;
        }

        @Override
        public @NotNull NamespacedKey namespaceKey() {
            return new NamespacedKey("homelandsecurity", "replay_actor_test");
        }

        @Override
        public @NotNull Component name() {
            return Component.text("Recording actor");
        }

        @Override
        public @NotNull Component description() {
            return Component.text("An actor that records who it was shown to and nothing else.");
        }

        @Override
        public @NotNull UUID actorUniqueIdentifier() {
            return actorUniqueIdentifier;
        }

        @Override
        public @NotNull Location currentLocation() {
            return new Location(null, 0.0D, 0.0D, 0.0D);
        }

        @Override
        public @NotNull String displayNameText() {
            return "Recording actor";
        }

        /** Mocked rather than built: a track is the other half of the taxonomy and moves on its own. */
        @Override
        public @NotNull ReplayActorTrack track() {
            return Mockito.mock(ReplayActorTrack.class);
        }

        @Override
        public void spawn(@NotNull Player viewer, @NotNull ReplayPose pose) {
            showTo(viewer);
        }

        @Override
        public void despawn(@NotNull Player viewer) {
            hideFrom(viewer);
        }

        @Override
        public void apply(
                @NotNull Collection<Player> applyViewers,
                @NotNull ReplayPose pose,
                @NotNull ReplayActorGuidance guidance,
                boolean teleport,
                @NotNull PlaybackDirection playbackDirection
        ) {
        }

        @Override
        public void playEffect(@NotNull Collection<Player> effectViewers, @NotNull ReplayKeyframeEffect effect) {
        }

        @Override
        public void playProjectileLaunch(
                @NotNull Collection<Player> effectViewers,
                @NotNull ReplayProjectileShot projectileShot
        ) {
        }

        @Override
        public void setDrawingWeapon(@NotNull Collection<Player> weaponViewers, boolean drawing) {
        }
    }

    private static @NotNull Player viewer() {
        Player viewer = Mockito.mock(Player.class);
        Mockito.when(viewer.getUniqueId()).thenReturn(UUID.randomUUID());
        return viewer;
    }

    @Test
    void aRegisteredActorIsReachableByEveryTypeItIs() {
        ReplayComponentManager components = new ReplayComponentManagerImp();
        RecordingActor actor = new RecordingActor();

        components.register(actor);

        // Indexed under every replay-component type it implements, not only the one it was
        // registered as: asking a replay for its actors and asking it for its stage must both find
        // the same object.
        Assertions.assertThat(components.getComponentsByType(ReplayActor.class)).containsExactly(actor);
        Assertions.assertThat(components.getComponentsByType(ReplayStageComponent.class)).containsExactly(actor);
        Assertions.assertThat(components.getComponentsByType(ReplayComponent.class)).contains(actor);
        Assertions.assertThat(components.getStageComponent(actor.uniqueIdentifier())).containsSame(actor);
    }

    @Test
    void showAllToAndHideAllFromReachTheActor() {
        ReplayComponentManager components = new ReplayComponentManagerImp();
        RecordingActor actor = new RecordingActor();
        components.register(actor);
        Player joiner = viewer();

        components.showAllTo(joiner);
        Assertions.assertThat(actor.viewers()).containsExactly(joiner.getUniqueId());

        components.hideAllFrom(joiner);
        Assertions.assertThat(actor.viewers()).isEmpty();
    }

    @Test
    void destroyingEverythingDestroysTheActorAndForgetsIt() {
        ReplayComponentManager components = new ReplayComponentManagerImp();
        RecordingActor actor = new RecordingActor();
        components.register(actor);
        components.showAllTo(viewer());

        components.destroyAll();

        Assertions.assertThat(actor.destroyed).isTrue();
        Assertions.assertThat(actor.viewers()).isEmpty();
        Assertions.assertThat(components.getComponentsByType(ReplayActor.class)).isEmpty();
    }
}
