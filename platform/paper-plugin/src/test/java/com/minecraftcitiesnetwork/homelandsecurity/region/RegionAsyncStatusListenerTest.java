package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.FugitiveManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ServerTicks;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.player.User;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.LogRecord;

/**
 * The client's move packets say a player crossed a region's line; the server applies the same move
 * on its own thread, a tick later or not at all. A region event is fired only once the server's own
 * position agrees with it. Fired at once, the fugitive check sometimes read a prisoner one step back
 * inside the jail, started no countdown, and was never asked again.
 */
class RegionAsyncStatusListenerTest {

    /** The jail is every block with x below 31; the line the prisoners in the live test cross. */
    private static final int JAIL_EDGE = 31;
    /** A courtyard beyond the jail, from x 33. */
    private static final int COURTYARD_START = 33;

    private final World world = Mockito.mock(World.class);
    private final Player prisoner = Mockito.mock(Player.class);
    private final Region jail = region("jail");
    private final Region courtyard = region("courtyard");
    private final PoliceRegionManager regions = Mockito.mock(PoliceRegionManager.class);
    private final FugitiveManager fugitives = Mockito.mock(FugitiveManager.class);
    private final ServerTicks server = new ServerTicks();
    private final List<Event> published = new ArrayList<>();
    /** Where the server had the prisoner each time the fugitive check asked. */
    private final List<Double> scannedAtX = new ArrayList<>();
    private final Loggers.Recorded log = Loggers.recording();
    /** What the next exit event a listener is handed throws, as a failing handler would; empty for nothing. */
    private Optional<Throwable> nextExitFails = Optional.empty();
    private RegionAsyncStatusListener listener;

    @BeforeEach
    void setUp() {
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        Mockito.when(prisoner.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(prisoner.getWorld()).thenReturn(world);
        serverHas(30.5);

        Mockito.when(regions.allPoliceRegions()).thenReturn(Map.<PoliceFlagType, Collection<Region>>of(
                PoliceFlagType.JAIL, List.of(jail), PoliceFlagType.PROCESSING_ROOM, List.of(courtyard)));
        Mockito.when(regions.isInsideRegion(ArgumentMatchers.any(Vector.class), ArgumentMatchers.eq(jail)))
                .thenAnswer(call -> call.<Vector>getArgument(0).getBlockX() < JAIL_EDGE);
        Mockito.when(regions.isInsideRegion(ArgumentMatchers.any(Vector.class), ArgumentMatchers.eq(courtyard)))
                .thenAnswer(call -> call.<Vector>getArgument(0).getBlockX() >= COURTYARD_START);

        Mockito.when(server.server().getPlayer(Players.ALICE)).thenReturn(prisoner);

        Mockito.when(fugitives.scanFugitive(prisoner)).thenAnswer(call -> scannedAtX.add(Positions.of(prisoner).getX()));
        JailingManager jailing = Mockito.mock(JailingManager.class);
        Mockito.when(jailing.fugitiveManager()).thenReturn(fugitives);
        RegionListener regionListener = new RegionListener(() -> regions, () -> jailing, () -> {
            throw new IllegalStateException("not read");
        });

        listener = new RegionAsyncStatusListener(server.plugin(), log.logger(), () -> true, () -> regions, event -> {
            if (nextExitFails.isPresent() && event instanceof PlayerExitRegionEvent) {
                Throwable failure = nextExitFails.get();
                nextExitFails = Optional.empty();
                if (failure instanceof Error error) {
                    throw error;
                }
                throw (RuntimeException) failure;
            }
            published.add(event);
            if (event instanceof PlayerExitRegionEvent exit) {
                regionListener.onPlayerExitRegion(exit);
            }
        });

        // In their cell when the test begins: their first position enters the jail.
        sent(30.5);
        server.tick();
        Assertions.assertThat(names(published)).containsExactly("enter jail");
        published.clear();
    }

    @Test
    @DisplayName("An exit the server applies a tick late fires once it has, and the fugitive check sees them outside")
    void exitWaitsForTheServer() {
        sent(31.04);
        // The server has not applied the step yet: one diagonal step short of the line.
        serverHas(30.835);
        server.tick();
        Assertions.assertThat(published).isEmpty();

        serverHas(31.04);
        server.tick();

        Assertions.assertThat(names(published)).containsExactly("exit jail");
        Assertions.assertThat(scannedAtX).containsExactly(31.04);
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("An exit the server never applies fires nothing, and the next real crossing fires")
    void exitTheServerNeverAppliesIsDropped() {
        sent(31.04);
        server.ticks(20);
        Assertions.assertThat(published).isEmpty();
        Assertions.assertThat(server.idle()).isTrue();

        // Now they really step out, to the very spot the dropped packet named.
        serverHas(31.04);
        sent(31.04);
        server.tick();

        Assertions.assertThat(names(published)).containsExactly("exit jail");
        Assertions.assertThat(scannedAtX).containsExactly(31.04);
    }

    @Test
    @DisplayName("Out and back before the server moves them is no crossing at all")
    void outAndBackIsNothing() {
        sent(31.04);
        sent(30.5);
        server.tick();
        server.ticks(20);

        Assertions.assertThat(published).isEmpty();
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("A crossing that agrees at once still waits for the one before it")
    void crossingsKeepTheirOrder() {
        sent(31.5);
        sent(COURTYARD_START + 0.5);
        serverHas(30.835);
        server.tick();
        Assertions.assertThat(published).isEmpty();

        serverHas(COURTYARD_START + 0.5);
        server.tick();

        Assertions.assertThat(names(published)).containsExactly("exit jail", "enter courtyard");
    }

    @Test
    @DisplayName("A crossing whose handler throws is logged and dropped, and the next crossing still fires")
    void aFailingCrossingDoesNotStopTheNext() {
        nextExitFails = Optional.of(new IllegalStateException("a handler failed"));
        serverHas(31.04);
        sent(31.04);
        server.tick();
        Assertions.assertThat(published).isEmpty();
        Assertions.assertThat(server.idle()).isTrue();

        serverHas(COURTYARD_START + 0.5);
        sent(COURTYARD_START + 0.5);
        server.tick();

        Assertions.assertThat(names(published)).containsExactly("enter courtyard");
        Assertions.assertThat(failuresLogged()).hasSize(1);
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("A crossing whose handler throws an Error leaves no queue behind, and the next crossing still fires")
    void anErrorLeavesNoQueueBehind() {
        nextExitFails = Optional.of(new AssertionError("a handler broke"));
        serverHas(31.04);
        sent(31.04);
        Assertions.assertThatThrownBy(server::tick).isInstanceOf(AssertionError.class);
        Assertions.assertThat(server.idle()).isTrue();

        // A queue left behind with no retry would hold this crossing for good.
        serverHas(COURTYARD_START + 0.5);
        sent(COURTYARD_START + 0.5);
        server.tick();

        Assertions.assertThat(names(published)).containsExactly("enter courtyard");
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("A crossing whose check of the server's position throws is logged and dropped, and the next still fires")
    void aFailingCheckDoesNotStopTheNext() {
        Mockito.when(prisoner.getLocation())
                .thenThrow(new IllegalStateException("the world unloaded"))
                .thenReturn(new Location(world, 31.04, 100, 0.5));
        sent(31.04);
        server.tick();
        Assertions.assertThat(published).isEmpty();
        Assertions.assertThat(server.idle()).isTrue();

        serverHas(COURTYARD_START + 0.5);
        sent(COURTYARD_START + 0.5);
        server.tick();

        Assertions.assertThat(names(published)).containsExactly("enter courtyard");
        Assertions.assertThat(failuresLogged()).hasSize(1);
    }

    @Test
    @DisplayName("A crossing seen again once a dropped one set the tracker back is not acted on twice, while it waits")
    void aCrossingSeenAgainWhileQueuedFiresOnce() {
        // Out of the jail and into the courtyard; the server never makes the first step.
        sent(31.5);
        sent(COURTYARD_START + 0.5);
        server.ticks(6);
        Assertions.assertThat(published).isEmpty();

        // The exit was dropped and the tracker set back to the cell, so this packet sees both again.
        sent(COURTYARD_START + 1);
        server.tick();
        Assertions.assertThat(published).isEmpty();

        serverHas(COURTYARD_START + 1);
        server.tick();
        server.ticks(20);

        Assertions.assertThat(names(published)).containsExactly("enter courtyard", "exit jail");
        Assertions.assertThat(scannedAtX).containsExactly(COURTYARD_START + 1.0);
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("A crossing seen again once a dropped one set the tracker back is not acted on twice, once acted on")
    void aCrossingSeenAgainAfterItFiredFiresOnce() {
        sent(31.5);
        sent(COURTYARD_START + 0.5);
        server.ticks(6);

        // The server reaches the courtyard before the next tick, which acts on the waiting entry first.
        serverHas(COURTYARD_START + 0.5);
        sent(COURTYARD_START + 1);
        server.tick();
        server.ticks(20);

        Assertions.assertThat(names(published)).containsExactly("enter courtyard", "exit jail");
        Assertions.assertThat(server.idle()).isTrue();
    }

    @Test
    @DisplayName("A player who leaves and joins again inside a region enters it again")
    void aRejoinInsideEntersAgain() {
        UserDisconnectEvent disconnect = Mockito.mock(UserDisconnectEvent.class);
        User user = Mockito.mock(User.class);
        Mockito.when(disconnect.getUser()).thenReturn(user);
        Mockito.when(user.getUUID()).thenReturn(Players.ALICE);
        listener.onUserDisconnect(disconnect);

        sent(30.5);
        server.tick();

        Assertions.assertThat(names(published)).containsExactly("enter jail");
    }

    private List<LogRecord> failuresLogged() {
        return log.records().stream()
                .filter(record -> record.getLevel().equals(Level.SEVERE) && record.getThrown() != null)
                .toList();
    }

    private void sent(double x) {
        listener.moved(Players.ALICE, Players.OVERWORLD, new Vector(x, 100, 0.5));
    }

    private void serverHas(double x) {
        Mockito.when(prisoner.getLocation()).thenReturn(new Location(world, x, 100, 0.5));
    }

    private static List<String> names(List<Event> events) {
        return events.stream().map(event -> switch (event) {
            case PlayerEnterRegionEvent enter -> "enter " + enter.region().identifier();
            case PlayerExitRegionEvent exit -> "exit " + exit.region().identifier();
            default -> event.getEventName();
        }).toList();
    }

    private static Region region(String identifier) {
        Region region = Mockito.mock(Region.class);
        Mockito.when(region.identifier()).thenReturn(identifier);
        Mockito.when(region.worldUniqueIdentifier()).thenReturn(Players.OVERWORLD);
        return region;
    }
}
