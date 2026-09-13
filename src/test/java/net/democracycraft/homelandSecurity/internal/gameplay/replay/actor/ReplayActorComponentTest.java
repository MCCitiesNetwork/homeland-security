package net.democracycraft.homelandSecurity.internal.gameplay.replay.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.democracycraft.homelandSecurity.api.gameplay.replay.PlaybackDirection;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponent;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentManager;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayStageComponent;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.ReplayActor;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.ReplayNavigationContext;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayProjectileShot;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.ReplayComponentManagerImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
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
        public @NotNull UUID getUniqueIdentifier() {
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
        public @NotNull Collection<UUID> getViewers() {
            return viewers;
        }

        @Override
        public void destroy() {
            viewers.clear();
            destroyed = true;
        }

        @Override
        public @NotNull NamespacedKey getNamespaceKey() {
            return new NamespacedKey("homelandsecurity", "replay_actor_test");
        }

        @Override
        public @NotNull Component getName() {
            return Component.text("Recording actor");
        }

        @Override
        public @NotNull Component getDescription() {
            return Component.text("An actor that records who it was shown to and nothing else.");
        }

        @Override
        public @NotNull UUID getActorUniqueIdentifier() {
            return actorUniqueIdentifier;
        }

        @Override
        public @NotNull Location getCurrentLocation() {
            return new Location(null, 0.0D, 0.0D, 0.0D);
        }

        @Override
        public @NotNull String getDisplayNameText() {
            return "Recording actor";
        }

        /** Mocked rather than built: a track is the other half of the taxonomy and moves on its own. */
        @Override
        public @NotNull ReplayActorTrack getTrack() {
            return mock(ReplayActorTrack.class);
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
                @Nullable ReplayNavigationContext navigationContext,
                boolean teleport,
                @Nullable ReplayKeyframe authoredFacingKeyframe,
                @NotNull PlaybackDirection playbackDirection
        ) {
        }

        @Override
        public void playEffect(
                @NotNull Collection<Player> effectViewers,
                @NotNull ReplayKeyframeEffect effect,
                @Nullable ReplayProjectileShot projectileShot
        ) {
        }

        @Override
        public void setDrawingWeapon(@NotNull Collection<Player> weaponViewers, boolean drawing) {
        }
    }

    private static @NotNull Player viewer() {
        Player viewer = mock(Player.class);
        when(viewer.getUniqueId()).thenReturn(UUID.randomUUID());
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
        assertThat(components.getComponentsByType(ReplayActor.class)).containsExactly(actor);
        assertThat(components.getComponentsByType(ReplayStageComponent.class)).containsExactly(actor);
        assertThat(components.getComponentsByType(ReplayComponent.class)).contains(actor);
        assertThat(components.getStageComponent(actor.getUniqueIdentifier())).isSameAs(actor);
    }

    @Test
    void showAllToAndHideAllFromReachTheActor() {
        ReplayComponentManager components = new ReplayComponentManagerImp();
        RecordingActor actor = new RecordingActor();
        components.register(actor);
        Player joiner = viewer();

        components.showAllTo(joiner);
        assertThat(actor.getViewers()).containsExactly(joiner.getUniqueId());

        components.hideAllFrom(joiner);
        assertThat(actor.getViewers()).isEmpty();
    }

    @Test
    void destroyingEverythingDestroysTheActorAndForgetsIt() {
        ReplayComponentManager components = new ReplayComponentManagerImp();
        RecordingActor actor = new RecordingActor();
        components.register(actor);
        components.showAllTo(viewer());

        components.destroyAll();

        assertThat(actor.destroyed).isTrue();
        assertThat(actor.getViewers()).isEmpty();
        assertThat(components.getComponentsByType(ReplayActor.class)).isEmpty();
    }
}
