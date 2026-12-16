package com.minecraftcitiesnetwork.homelandsecurity.replay;

import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayScriptComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayStageComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayActorTrackImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayKeyframeImp;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The indexing contract of one replay's components: filed under every type they are assignable to,
 * looked up by identity only where identity exists, and taken back out of every index they went
 * into. A component that survives an unregister in one index is a marker that keeps being shown to
 * joining viewers after the replay has retired it.
 * <p>
 * The stage components here are a local fake rather than a real actor: what is under test is the
 * registry, and depending on the actor classes would make this fail for reasons of their own.
 */
class ReplayComponentManagerImpTest {

    @Test
    @DisplayName("a keyframe is findable as itself, as a script component and as a component")
    void indexesUnderEveryAssignableType() {
        ReplayComponentManagerImp manager = new ReplayComponentManagerImp();
        ReplayKeyframeImp keyframe = keyframe(1_000L);

        manager.register(keyframe);

        Assertions.assertThat(manager.getComponentsByType(ReplayKeyframeImp.class)).containsExactly(keyframe);
        Assertions.assertThat(manager.getComponentsByType(ReplayKeyframe.class)).containsExactly(keyframe);
        Assertions.assertThat(manager.getComponentsByType(ReplayScriptComponent.class)).containsExactly(keyframe);
        Assertions.assertThat(manager.getComponentsByType(ReplayComponent.class)).containsExactly(keyframe);
        Assertions.assertThat(manager.components()).containsExactly(keyframe);
        Assertions.assertThat(manager.getComponentsByType(ReplayStageComponent.class))
                .as("a keyframe has nothing to render and nothing to destroy")
                .isEmpty();
    }

    @Test
    @DisplayName("kinds are told apart: a track query never answers with keyframes")
    void queriesAreScopedToTheirType() {
        ReplayComponentManagerImp manager = new ReplayComponentManagerImp();
        ReplayKeyframeImp keyframe = keyframe(1_000L);
        ReplayActorTrackImp track = new ReplayActorTrackImp(Players.ALICE, List.of(keyframe, keyframe(2_000L)));
        FakeStageComponent marker = new FakeStageComponent();

        manager.register(keyframe);
        manager.register(track);
        manager.register(marker);

        Assertions.assertThat(manager.getComponentsByType(ReplayActorTrack.class)).containsExactly(track);
        Assertions.assertThat(manager.getComponentsByType(ReplayKeyframe.class)).containsExactly(keyframe);
        Assertions.assertThat(manager.getComponentsByType(ReplayStageComponent.class)).containsExactly(marker);
        Assertions.assertThat(manager.getComponentsByType(ReplayScriptComponent.class))
                .as("registration order, so two reads of one screen list the same thing twice")
                .containsExactly(keyframe, track);
        Assertions.assertThat(manager.components()).containsExactly(keyframe, track, marker);
    }

    @Test
    @DisplayName("identity lookup finds stage components, and script components have no identity")
    void looksUpStageComponentsByIdentity() {
        ReplayComponentManagerImp manager = new ReplayComponentManagerImp();
        FakeStageComponent actor = new FakeStageComponent();
        ReplayKeyframeImp keyframe = keyframe(1_000L);

        manager.register(actor);
        manager.register(keyframe);

        Assertions.assertThat(manager.getStageComponent(actor.uniqueIdentifier())).containsSame(actor);
        Assertions.assertThat(manager.getStageComponent(UUID.randomUUID()))
                .as("nothing here holds that identity")
                .isEmpty();
    }

    @Test
    void unregisterRemovesFromEveryIndex() {
        ReplayComponentManagerImp manager = new ReplayComponentManagerImp();
        FakeStageComponent actor = new FakeStageComponent();
        FakeStageComponent marker = new FakeStageComponent();
        ReplayKeyframeImp keyframe = keyframe(1_000L);
        manager.register(actor);
        manager.register(marker);
        manager.register(keyframe);

        manager.unregister(actor);

        Assertions.assertThat(manager.components()).containsExactly(marker, keyframe);
        Assertions.assertThat(manager.getComponentsByType(ReplayStageComponent.class)).containsExactly(marker);
        Assertions.assertThat(manager.getComponentsByType(FakeStageComponent.class)).containsExactly(marker);
        Assertions.assertThat(manager.getStageComponent(actor.uniqueIdentifier())).isEmpty();
        Assertions.assertThat(actor.destroyCalls)
                .as("unregistering hands a component elsewhere; only the caller decides to retire it")
                .isZero();

        manager.unregister(keyframe);

        Assertions.assertThat(manager.getComponentsByType(ReplayKeyframe.class)).isEmpty();
        Assertions.assertThat(manager.getComponentsByType(ReplayScriptComponent.class)).isEmpty();
        Assertions.assertThat(manager.components()).containsExactly(marker);
    }

    @Test
    @DisplayName("showing and hiding reach every stage component and skip the script")
    void showsAndHidesTheStageOnly() {
        ReplayComponentManagerImp manager = new ReplayComponentManagerImp();
        FakeStageComponent actor = new FakeStageComponent();
        FakeStageComponent marker = new FakeStageComponent();
        manager.register(actor);
        manager.register(marker);
        manager.register(keyframe(1_000L));

        UUID viewerUniqueIdentifier = UUID.randomUUID();
        Player viewer = Mockito.mock(Player.class);
        Mockito.when(viewer.getUniqueId()).thenReturn(viewerUniqueIdentifier);

        manager.showAllTo(viewer);

        Assertions.assertThat(actor.viewers()).containsExactly(viewerUniqueIdentifier);
        Assertions.assertThat(marker.viewers()).containsExactly(viewerUniqueIdentifier);

        manager.hideAllFrom(viewer);

        Assertions.assertThat(actor.viewers()).isEmpty();
        Assertions.assertThat(marker.viewers()).isEmpty();
    }

    @Test
    @DisplayName("destroyAll destroys every stage component exactly once and forgets everything")
    void destroyAllDestroysEveryStageComponentOnce() {
        ReplayComponentManagerImp manager = new ReplayComponentManagerImp();
        FakeStageComponent actor = new FakeStageComponent();
        FakeStageComponent marker = new FakeStageComponent();
        manager.register(actor);
        manager.register(marker);
        manager.register(keyframe(1_000L));

        manager.destroyAll();

        // Once, not once per index: a component sits in as many type lists as it has supertypes,
        // and destroying it through each of them would tear the same NPC down four times over.
        Assertions.assertThat(actor.destroyCalls).isOne();
        Assertions.assertThat(marker.destroyCalls).isOne();
        Assertions.assertThat(manager.components()).isEmpty();
        Assertions.assertThat(manager.getComponentsByType(ReplayStageComponent.class)).isEmpty();
        Assertions.assertThat(manager.getStageComponent(actor.uniqueIdentifier())).isEmpty();
    }

    private static ReplayKeyframeImp keyframe(long timeMs) {
        return new ReplayKeyframeImp(
                timeMs, 10.5, 64.0, -20.25, 30.0f, 5.0f, new byte[] {11, 12}, false, Set.of());
    }

    /**
     * A stage component with nothing behind it: it records what was asked of it and puts no packet
     * anywhere. Deliberately not a real actor - the registry is what is under test.
     */
    private static final class FakeStageComponent implements ReplayStageComponent {

        private static final NamespacedKey KEY = new NamespacedKey("homelandsecurity", "fake_stage_component");

        private final UUID uniqueIdentifier = UUID.randomUUID();
        private final Set<UUID> viewers = new LinkedHashSet<>();
        private int destroyCalls;

        @Override
        public @NotNull UUID uniqueIdentifier() {
            return uniqueIdentifier;
        }

        @Override
        public void showTo(@NotNull Player viewer) {
            // A set, so showing twice is the no-op the interface promises.
            viewers.add(viewer.getUniqueId());
        }

        @Override
        public void hideFrom(@NotNull Player viewer) {
            viewers.remove(viewer.getUniqueId());
        }

        @Override
        public @NotNull Collection<UUID> viewers() {
            return List.copyOf(viewers);
        }

        @Override
        public void destroy() {
            destroyCalls++;
            viewers.clear();
        }

        @Override
        public @NotNull NamespacedKey namespaceKey() {
            return KEY;
        }

        @Override
        public @NotNull Component name() {
            return Component.text("Fake stage component");
        }

        @Override
        public @NotNull Component description() {
            return Component.text("A stage component that records what was asked of it.");
        }
    }
}
