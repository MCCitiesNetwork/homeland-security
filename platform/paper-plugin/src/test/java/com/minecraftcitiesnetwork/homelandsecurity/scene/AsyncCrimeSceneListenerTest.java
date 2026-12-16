package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ServerTicks;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

/**
 * A crime scene's entry and exit are seen in the client's move packets and acted on the main thread,
 * where the server may not have applied the move yet. Entering decides whether to show the body by
 * where the server has the player against the whole scene. From the side that is safe, since the
 * entry fires 1.2 blocks inside the scene; from above or below there is no such margin, and a body
 * judged from one step outside was never shown until the detective left and came back.
 */
class AsyncCrimeSceneListenerTest {

    /** The scene's box runs from y 85 to 115 around its centre. */
    private static final double TOP = 115;

    private final World world = Mockito.mock(World.class);
    private static final UUID CASE = UUID.fromString("5c7e1a2b-3d4f-4a6b-8c9d-0e1f2a3b4c5d");
    private final Player detective = Mockito.mock(Player.class);
    private final CrimeScene<?> scene = Mockito.mock(CrimeScene.class);
    private final ServerTicks server = new ServerTicks();
    private final CrimeSceneManager scenes = Mockito.mock(CrimeSceneManager.class);
    /** Whether the server had the detective inside the scene each time it was entered. */
    private final List<Boolean> enteredFromInside = new ArrayList<>();
    private final List<String> crossings = new ArrayList<>();
    private final Loggers.Recorded log = Loggers.recording();
    private AsyncCrimeSceneListener listener;

    @BeforeEach
    void setUp() {
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        Mockito.when(detective.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(detective.getWorld()).thenReturn(world);
        Mockito.when(detective.isOnline()).thenReturn(true);
        Mockito.when(server.server().getPlayer(Players.ALICE)).thenReturn(detective);

        Location centre = new Location(world, 0, 100, 0);
        Mockito.when(scene.centerLocation()).thenReturn(centre);
        Mockito.when(scene.world()).thenReturn(Optional.of(world));
        Mockito.when(scene.boundingBox()).thenAnswer(_ -> BoundingBox.of(centre, 15, 15, 15));
        Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.doReturn(investigation).when(scene).investigation();
        Mockito.doAnswer(_ -> {
            crossings.add("enter");
            enteredFromInside.add(scene.boundingBox().contains(Positions.of(detective).toVector()));
            return null;
        }).when(scene).managePlayerEntry(detective);
        Mockito.doAnswer(_ -> crossings.add("exit")).when(scene).managePlayerExit(detective);

        Mockito.when(scenes.scenes()).thenReturn(List.of(scene));
        Mockito.when(scenes.getSceneByInvestigationId(ArgumentMatchers.any())).thenReturn(Optional.of(scene));
        listener = new AsyncCrimeSceneListener(server.plugin(), log.logger(), () -> true, () -> scenes, () -> {
            throw new IllegalStateException("not read");
        });

        // Standing on the hill above the scene when the test begins.
        serverHas(TOP + 1);
        sent(TOP + 1);
        server.tick();
    }

    @Test
    @DisplayName("Dropping in from above is acted on once the server has them inside the scene")
    void entryFromAboveWaitsForTheServer() {
        sent(TOP - 0.5);
        // The server has not applied the drop yet: still above the scene.
        server.tick();
        Assertions.assertThat(crossings).isEmpty();

        serverHas(TOP - 0.5);
        server.tick();

        Assertions.assertThat(crossings).containsExactly("enter");
        Assertions.assertThat(enteredFromInside).containsExactly(true);
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("A drop the server never applies enters nothing, and the real one does")
    void entryTheServerNeverAppliesIsDropped() {
        sent(TOP - 0.5);
        server.ticks(20);
        Assertions.assertThat(crossings).isEmpty();
        Assertions.assertThat(server.idle()).isTrue();

        serverHas(TOP - 0.5);
        sent(TOP - 0.5);
        server.tick();

        Assertions.assertThat(crossings).containsExactly("enter");
        Assertions.assertThat(enteredFromInside).containsExactly(true);
    }

    @Test
    @DisplayName("Leaving through the top is acted on once the server has them out")
    void exitWaitsForTheServer() {
        serverHas(TOP - 0.5);
        sent(TOP - 0.5);
        server.tick();
        crossings.clear();

        sent(TOP + 0.5);
        server.tick();
        Assertions.assertThat(crossings).isEmpty();

        serverHas(TOP + 0.5);
        server.tick();
        Assertions.assertThat(crossings).containsExactly("exit");
    }

    @Test
    @DisplayName("A scene torn down while the entry waited is not entered")
    void entryIntoATornDownSceneIsDropped() {
        sent(TOP - 0.5);
        server.tick();
        Mockito.when(scenes.getSceneByInvestigationId(ArgumentMatchers.any())).thenReturn(Optional.empty());
        serverHas(TOP - 0.5);
        server.tick();

        Assertions.assertThat(crossings).isEmpty();
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("A scene torn down while the exit waited is still left, so nothing of it stays on screen")
    void exitFromATornDownSceneIsStillActedOn() {
        serverHas(TOP - 0.5);
        sent(TOP - 0.5);
        server.tick();
        crossings.clear();

        sent(TOP + 0.5);
        server.tick();
        Mockito.when(scenes.getSceneByInvestigationId(ArgumentMatchers.any())).thenReturn(Optional.empty());
        serverHas(TOP + 0.5);
        server.tick();

        Assertions.assertThat(crossings).containsExactly("exit");
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("From the side, a crossing is judged 1.2 blocks inside the scene")
    void sideEntryHasItsMargin() {
        // The scene's east side is at x 15. At ground level, on the scene's floor.
        serverHas(16, 100);
        sent(16, 100);
        server.tick();

        serverHas(14, 100);
        sent(14, 100);
        server.tick();
        Assertions.assertThat(crossings).isEmpty();

        serverHas(13.7, 100);
        sent(13.7, 100);
        server.tick();
        Assertions.assertThat(crossings).containsExactly("enter");
        Assertions.assertThat(enteredFromInside).containsExactly(true);
    }

    @Test
    @DisplayName("An entry whose work throws is logged and dropped, and the exit after it is still acted on")
    void aFailingEntryDoesNotStopTheExit() {
        Mockito.doThrow(new IllegalStateException("the body is gone")).when(scene).managePlayerEntry(detective);
        serverHas(TOP - 0.5);
        sent(TOP - 0.5);
        server.tick();
        Assertions.assertThat(server.idle()).isTrue();

        serverHas(TOP + 0.5);
        sent(TOP + 0.5);
        server.tick();

        Assertions.assertThat(crossings).containsExactly("exit");
        Assertions.assertThat(log.records()).filteredOn(record -> record.getLevel().equals(Level.SEVERE) && record.getThrown() != null)
                .hasSize(1);
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("An entry whose check of the server's world throws is logged and dropped, and the next entry is acted on")
    void aFailingCheckDoesNotStopTheNext() {
        Mockito.when(detective.getWorld()).thenThrow(new IllegalStateException("the world unloaded")).thenReturn(world);
        serverHas(TOP - 0.5);
        sent(TOP - 0.5);
        server.tick();
        Assertions.assertThat(crossings).isEmpty();
        Assertions.assertThat(server.idle()).isTrue();

        // Out and in again.
        serverHas(TOP + 0.5);
        sent(TOP + 0.5);
        server.tick();
        serverHas(TOP - 0.5);
        sent(TOP - 0.5);
        server.tick();

        Assertions.assertThat(crossings).containsExactly("exit", "enter");
        Assertions.assertThat(log.records()).filteredOn(record -> record.getLevel().equals(Level.SEVERE) && record.getThrown() != null)
                .hasSize(1);
    }

    @Test
    @DisplayName("A scene whose world was unloaded is passed over, and the scenes after it are still judged")
    void aSceneInAnUnloadedWorldIsPassedOver() {
        CrimeScene<?> unloaded = Mockito.mock(CrimeScene.class);
        Mockito.when(unloaded.world()).thenReturn(Optional.empty());
        Mockito.when(unloaded.boundingBox()).thenReturn(BoundingBox.of(new Vector(0, 100, 0), 15, 15, 15));
        Mockito.when(scenes.scenes()).thenReturn(List.of(unloaded, scene));

        serverHas(TOP - 0.5);
        sent(TOP - 0.5);
        server.tick();

        Assertions.assertThat(crossings).containsExactly("enter");
    }

    private void sent(double y) {
        sent(0.5, y);
    }

    private void sent(double x, double y) {
        listener.moved(Players.ALICE, Players.OVERWORLD, new Vector(x, y, 0.5));
    }

    private void serverHas(double y) {
        serverHas(0.5, y);
    }

    private void serverHas(double x, double y) {
        Mockito.when(detective.getLocation()).thenReturn(new Location(world, x, y, 0.5));
    }
}
