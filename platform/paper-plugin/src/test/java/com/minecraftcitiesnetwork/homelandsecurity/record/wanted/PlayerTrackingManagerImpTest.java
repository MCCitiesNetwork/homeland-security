package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.presence.PresenceFilter;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager.StartResult;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.guide.ProcessingGuideSettings;
import com.minecraftcitiesnetwork.homelandsecurity.presence.HidingFilter;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A reload that switches tracking off ends the tracks that were running, held ones included, and a
 * track is held while its target is offline.
 */
class PlayerTrackingManagerImpTest {

    /** The shipped {@code tracking.switched-off-line}, with the prefix's plain text in front of it. */
    private static final String SWITCHED_OFF = "Tracking was switched off. You're no longer tracking Morgan.";

    /** More base ticks than any interval the settings allow, so one run of the task draws every track. */
    private static final int TICKS_FOR_ONE_DRAW = 40;

    @BeforeAll
    static void loadMessages() throws IOException {
        try (InputStream stream = PlayerTrackingManagerImpTest.class.getResourceAsStream("/messages.yml")) {
            Assertions.assertThat(stream).isNotNull();
            Messages.apply(ConfigYaml.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8)));
        }
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** The one chat line {@code officer} was sent. */
    private static String lineSentTo(Player officer) {
        ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(officer).sendMessage(sent.capture());
        return plain(sent.getValue());
    }

    private static PlayerTrackingSettings settings(String line) {
        return new PlayerTrackingSettings(line, "", 5, 40, 3.0, List.of(), List.of(), List.of(), "");
    }

    /** Reaches the protected steps the tick asks of each track before it draws one. */
    private static final class Drawing extends PlayerTrackingManagerImp {
        Drawing(@NotNull Plugin plugin, @NotNull AtomicReference<PlayerTrackingSettings> config) {
            this(plugin, config, List.of());
        }

        Drawing(@NotNull Plugin plugin, @NotNull AtomicReference<PlayerTrackingSettings> config, @NotNull List<PresenceFilter> filters) {
            super(plugin, config::get, () -> Mockito.mock(ProcessingGuideSettings.class), () -> Mockito.mock(DirectionService.class),
                    new Visibility(plugin.getServer(), () -> filters));
        }

        TrackingSession sessionOf(@NotNull Player officer) {
            return getSession(officer.getUniqueId()).orElseThrow();
        }

        /** Whether the tick passes the track over, drawing nothing, asked in the tick's order. */
        boolean passedOver(@NotNull Player officer) {
            TrackingSession session = getSession(officer.getUniqueId()).orElseThrow();
            return endedBeforeDrawing(officer, session) || isWaiting(officer, session);
        }
    }

    @Test
    @DisplayName("a reload that blanks the tracking line ends the running track")
    void reloadEndsTracks() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        AtomicReference<PlayerTrackingSettings> config = new AtomicReference<>(settings("%distance%"));
        Drawing manager = new Drawing(plugin, config);
        Player officer = Mockito.mock(Player.class);
        UUID officerId = UUID.randomUUID();
        Mockito.when(officer.getUniqueId()).thenReturn(officerId);
        Mockito.when(officer.hasPermission(HomelandSecurityPermission.OFFICER.permission())).thenReturn(true);
        UUID targetId = UUID.randomUUID();
        Mockito.when(server.getPlayer(targetId)).thenReturn(Mockito.mock(Player.class));
        Assertions.assertThat(manager.startTracking(officer, targetId, "Morgan")).isEqualTo(StartResult.STARTED);
        Assertions.assertThat(manager.isTracking(officerId)).isTrue();

        config.set(settings(""));
        Assertions.assertThat(manager.passedOver(officer)).isTrue();

        Assertions.assertThat(manager.isTracking(officerId)).isFalse();
        Assertions.assertThat(lineSentTo(officer)).endsWith(SWITCHED_OFF);
    }

    @Test
    @DisplayName("the tick ends a running track once a reload blanks the tracking line, and says so")
    void theTickEndsTracksAfterAReload() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        World world = Mockito.mock(World.class);
        Player officer = Mockito.mock(Player.class);
        UUID officerId = UUID.randomUUID();
        Mockito.when(officer.getUniqueId()).thenReturn(officerId);
        Mockito.when(officer.getWorld()).thenReturn(world);
        Mockito.when(officer.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        Mockito.when(server.getPlayer(officerId)).thenReturn(officer);
        Player target = Mockito.mock(Player.class);
        UUID targetId = UUID.randomUUID();
        Mockito.when(target.isOnline()).thenReturn(true);
        Mockito.when(target.getLocation()).thenReturn(new Location(world, 30, 64, 40));
        Mockito.when(server.getPlayer(targetId)).thenReturn(target);
        AtomicReference<PlayerTrackingSettings> config = new AtomicReference<>(settings("%distance%"));
        PlayerTrackingManagerImp manager = new PlayerTrackingManagerImp(plugin, config::get,
                () -> Mockito.mock(ProcessingGuideSettings.class), () -> Mockito.mock(DirectionService.class),
                new Visibility(server, List::of));
        Runnable tick = started(manager, plugin);
        Assertions.assertThat(manager.startTracking(officer, targetId, "Morgan")).isEqualTo(StartResult.STARTED);

        config.set(settings(""));
        for (int run = 0; run < TICKS_FOR_ONE_DRAW; run++) {
            tick.run();
        }

        Assertions.assertThat(manager.isTracking(officerId)).isFalse();
        Assertions.assertThat(lineSentTo(officer)).endsWith(SWITCHED_OFF);
    }

    /** Starts {@code manager}'s repeating task on a mocked scheduler, and hands back what it runs. */
    private static Runnable started(PlayerTrackingManagerImp manager, Plugin plugin) {
        BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        Mockito.when(scheduler.runTaskTimer(Mockito.eq(plugin), task.capture(), Mockito.anyLong(), Mockito.anyLong()))
                .thenReturn(Mockito.mock(BukkitTask.class));
        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            manager.start();
        }
        return task.getValue();
    }

    @Test
    @DisplayName("no track starts when tracking is off, the officer is the target or the target is offline")
    void refusesToStart() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        AtomicReference<PlayerTrackingSettings> config = new AtomicReference<>(settings(""));
        Drawing manager = new Drawing(plugin, config);
        Player officer = Mockito.mock(Player.class);
        UUID officerId = UUID.randomUUID();
        Mockito.when(officer.getUniqueId()).thenReturn(officerId);
        Mockito.when(officer.hasPermission(HomelandSecurityPermission.OFFICER.permission())).thenReturn(true);
        UUID onlineId = UUID.randomUUID();
        Mockito.when(server.getPlayer(onlineId)).thenReturn(Mockito.mock(Player.class));

        Assertions.assertThat(manager.canStart(officer, onlineId)).isEqualTo(StartResult.SWITCHED_OFF);
        Assertions.assertThat(manager.startTracking(officer, onlineId, "Morgan")).isEqualTo(StartResult.SWITCHED_OFF);
        config.set(settings("%distance%"));
        Assertions.assertThat(manager.canStart(officer, onlineId)).isEqualTo(StartResult.STARTED);
        Assertions.assertThat(manager.isTracking(officerId)).isFalse();
        Assertions.assertThat(manager.startTracking(officer, officerId, "Me")).isEqualTo(StartResult.SELF);
        Assertions.assertThat(manager.startTracking(officer, UUID.randomUUID(), "Gone")).isEqualTo(StartResult.OFFLINE);
        Assertions.assertThat(manager.isTracking(officerId)).isFalse();
    }

    @Test
    @DisplayName("a target who logs out holds the track, and the officer is told once when they go and once when they are back")
    void aTrackWaitsForATargetWhoLoggedOut() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Drawing manager = new Drawing(plugin, new AtomicReference<>(settings("%distance%")));
        Player officer = Mockito.mock(Player.class);
        UUID officerId = UUID.randomUUID();
        Mockito.when(officer.getUniqueId()).thenReturn(officerId);
        Mockito.when(officer.hasPermission(HomelandSecurityPermission.OFFICER.permission())).thenReturn(true);
        UUID targetId = UUID.randomUUID();
        Player target = Mockito.mock(Player.class);
        Mockito.when(target.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(targetId)).thenReturn(target);
        manager.startTracking(officer, targetId, "Morgan");
        Assertions.assertThat(manager.passedOver(officer)).isFalse();

        Assertions.assertThat(manager.isDrawing(officerId)).isTrue();

        Mockito.when(server.getPlayer(targetId)).thenReturn(null);
        Assertions.assertThat(manager.isDrawing(officerId)).isFalse();
        Assertions.assertThat(manager.passedOver(officer)).isTrue();
        Assertions.assertThat(manager.passedOver(officer)).isTrue();
        Assertions.assertThat(manager.isTracking(officerId)).isTrue();
        Mockito.verify(officer, Mockito.times(1)).sendMessage(Mockito.any(Component.class));

        Mockito.when(server.getPlayer(targetId)).thenReturn(target);
        Assertions.assertThat(manager.isDrawing(officerId)).isTrue();
        Assertions.assertThat(manager.passedOver(officer)).isFalse();
        Assertions.assertThat(manager.passedOver(officer)).isFalse();
        Assertions.assertThat(manager.isTracking(officerId)).isTrue();
        Mockito.verify(officer, Mockito.times(2)).sendMessage(Mockito.any(Component.class));
    }

    @Test
    @DisplayName("a reload that switches tracking off ends a track held for a target who logged out, and says so once")
    void reloadEndsAWaitingTrack() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        AtomicReference<PlayerTrackingSettings> config = new AtomicReference<>(settings("%distance%"));
        Drawing manager = new Drawing(plugin, config);
        Player officer = Mockito.mock(Player.class);
        UUID officerId = UUID.randomUUID();
        Mockito.when(officer.getUniqueId()).thenReturn(officerId);
        Mockito.when(officer.hasPermission(HomelandSecurityPermission.OFFICER.permission())).thenReturn(true);
        UUID targetId = UUID.randomUUID();
        Player target = Mockito.mock(Player.class);
        Mockito.when(target.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(targetId)).thenReturn(target);
        manager.startTracking(officer, targetId, "Morgan");
        Mockito.when(server.getPlayer(targetId)).thenReturn(null);
        Assertions.assertThat(manager.passedOver(officer)).isTrue();
        Mockito.verify(officer, Mockito.times(1)).sendMessage(Mockito.any(Component.class));

        config.set(settings(""));
        Assertions.assertThat(manager.passedOver(officer)).isTrue();

        Assertions.assertThat(manager.isTracking(officerId)).isFalse();
        Assertions.assertThat(manager.isDrawing(officerId)).isFalse();
        Mockito.verify(officer, Mockito.times(2)).sendMessage(Mockito.any(Component.class));
    }

    @Test
    @DisplayName("an officer who loses the right to track has the track ended, held ones included, and is told once")
    void losingTheRightEndsTheTrack() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Drawing manager = new Drawing(plugin, new AtomicReference<>(settings("%distance%")));
        Player officer = Mockito.mock(Player.class);
        UUID officerId = UUID.randomUUID();
        Mockito.when(officer.getUniqueId()).thenReturn(officerId);
        Mockito.when(officer.hasPermission(HomelandSecurityPermission.OFFICER.permission())).thenReturn(true);
        UUID targetId = UUID.randomUUID();
        Player target = Mockito.mock(Player.class);
        Mockito.when(target.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(targetId)).thenReturn(target);
        manager.startTracking(officer, targetId, "Morgan");
        Mockito.when(server.getPlayer(targetId)).thenReturn(null);
        Assertions.assertThat(manager.passedOver(officer)).isTrue();
        Mockito.verify(officer, Mockito.times(1)).sendMessage(Mockito.any(Component.class));

        Mockito.when(officer.hasPermission(HomelandSecurityPermission.OFFICER.permission())).thenReturn(false);
        Assertions.assertThat(manager.passedOver(officer)).isTrue();

        Assertions.assertThat(manager.isTracking(officerId)).isFalse();
        Mockito.verify(officer, Mockito.times(2)).sendMessage(Mockito.any(Component.class));
    }

    @Test
    @DisplayName("a hidden target is offline to an officer who cannot see them: no track starts, and a running one is held until they are back")
    void aHiddenTargetIsOffline() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        HidingFilter filter = new HidingFilter();
        Drawing manager = new Drawing(plugin, new AtomicReference<>(settings("%distance%")), List.of(filter));
        Player officer = officer();
        Player seeing = officer();
        filter.letSee(seeing.getUniqueId());
        UUID targetId = UUID.randomUUID();
        Player target = Mockito.mock(Player.class);
        Mockito.when(target.getUniqueId()).thenReturn(targetId);
        Mockito.when(target.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(targetId)).thenReturn(target);
        Assertions.assertThat(manager.startTracking(officer, targetId, "Morgan")).isEqualTo(StartResult.STARTED);
        Assertions.assertThat(manager.startTracking(seeing, targetId, "Morgan")).isEqualTo(StartResult.STARTED);
        Assertions.assertThat(manager.passedOver(officer)).isFalse();

        filter.hide(targetId);

        Assertions.assertThat(manager.canStart(officer, targetId)).isEqualTo(StartResult.OFFLINE);
        Assertions.assertThat(manager.passedOver(officer)).isTrue();
        Assertions.assertThat(manager.currentTarget(officer, manager.sessionOf(officer))).isEmpty();
        Assertions.assertThat(lineSentTo(officer)).contains("Morgan logged off");
        Assertions.assertThat(manager.isTracking(officer.getUniqueId())).isTrue();
        Assertions.assertThat(manager.canStart(seeing, targetId)).isEqualTo(StartResult.STARTED);
        Assertions.assertThat(manager.passedOver(seeing)).isFalse();

        filter.show(targetId);

        Assertions.assertThat(manager.passedOver(officer)).isFalse();
    }

    private static Player officer() {
        Player officer = Mockito.mock(Player.class);
        UUID id = UUID.randomUUID();
        Mockito.when(officer.getUniqueId()).thenReturn(id);
        Mockito.when(officer.hasPermission(HomelandSecurityPermission.OFFICER.permission())).thenReturn(true);
        return officer;
    }
}
