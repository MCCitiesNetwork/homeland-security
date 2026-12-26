package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingEntry;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryEntity;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.PlayerRecordManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.region.PoliceRegionFlagRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.permission.PermissionsSettings;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

/**
 * What the published jailing entry point does when another plugin hands it a null: it refuses at once,
 * before the prisoner is moved, regrouped or written down. A null that surfaced later, in a task
 * scheduled after the teleport, would leave a player held with no sentence.
 */
class JailingManagerImpTest {

    private HomelandSecurity plugin;
    private JailingEntry entry;
    private JailingManagerImp jailing;
    private PoliceRegionManager policeRegions;
    private HomelandDatabase database;
    private FugitiveManagerImp fugitives;

    @BeforeEach
    void manager() {
        plugin = Mockito.mock(HomelandSecurity.class);
        Mockito.when(plugin.playerRecordManager()).thenReturn(Mockito.mock(PlayerRecordManagerImp.class));
        database = Mockito.mock(HomelandDatabase.class);
        Mockito.when(plugin.homelandDatabase()).thenReturn(database);
        // A mock answers null to the time limit; here the limit never runs out.
        Mockito.when(database.within(Mockito.any(), Mockito.any())).thenAnswer(call -> call.getArgument(0));
        entry = Mockito.mock(JailingEntry.class);
        policeRegions = Mockito.mock(PoliceRegionManager.class);
        fugitives = Mockito.mock(FugitiveManagerImp.class);
        jailing = new JailingManagerImp(Mockito.mock(RegionService.class),
                database, plugin, Loggers.quiet("JailingManagerImpTest"), plugin::playerRecordManager, plugin::permissionsConfig, plugin::permissionService,
                plugin::jailingConfig, plugin::jailNotificationService, plugin::policePayouts, plugin::fineDebts,
                plugin::payingGovernment, plugin::toolRegistry, () -> policeRegions, plugin::policeRegionFlagRegister, event -> { },
                _ -> fugitives);
    }

    @Test
    @DisplayName("loading the jail history is done only once its rows have been read, and a failed read ends it too")
    void theHistoryLoadEndsWithItsRead() {
        CompletableFuture<List<JailHistoryEntity>> rows = new CompletableFuture<>();
        Mockito.doReturn(rows).when(database).query(Mockito.eq(JailHistoryMapper.class), Mockito.any());

        CompletableFuture<Void> loaded = jailing.loadHistory();
        Assertions.assertThat(loaded).isNotDone();

        rows.completeExceptionally(new IllegalStateException("connection closed"));
        Assertions.assertThat(loaded).isCompleted();
    }

    @Test
    @DisplayName("a jailing with no reason throws before it touches the prisoner")
    void nullReasonThrowsFirst() {
        Assertions.assertThatNullPointerException()
                .isThrownBy(() -> jailing.jailPlayer(entry, null, 60_000L))
                .withMessageContaining("reason");
        Assertions.assertThatNullPointerException()
                .isThrownBy(() -> jailing.jailPlayer(entry, null, 60_000L, "note"))
                .withMessageContaining("reason");

        Mockito.verifyNoInteractions(entry);
        Mockito.verify(plugin, Mockito.never()).getServer();
        Assertions.assertThat(jailing.getActiveSentence(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("a jailing with no note throws before it touches the prisoner")
    void nullMetadataThrowsFirst() {
        Assertions.assertThatNullPointerException()
                .isThrownBy(() -> jailing.jailPlayer(entry, "reason", 60_000L, null))
                .withMessageContaining("metadata");

        Mockito.verifyNoInteractions(entry);
    }

    @Test
    @DisplayName("a second officer's jailing of a player whose first jailing is not stored yet is refused as already jailed")
    void aSecondJailingBeforeTheFirstIsStoredIsRefused() {
        UUID prisonerId = UUID.randomUUID();
        Player prisoner = prisoner(prisonerId);
        // The record never arrives, so the first sentence is accepted and not yet stored.
        Mockito.when(plugin.playerRecordManager().getOrCreateCriminalRecord(prisonerId))
                .thenReturn(new CompletableFuture<CriminalRecord>());

        JailResult first = jailing.jailPlayer(entry, "first", 60_000L);
        JailResult second = jailing.jailPlayer(entry, "second", 60_000L);

        Assertions.assertThat(first).isInstanceOf(JailResult.Jailed.class);
        Assertions.assertThat(second).isInstanceOf(JailResult.AlreadyJailed.class);
    }

    @Test
    @DisplayName("a booking that gets no answer within its limit lifts the mark, so the next jailing is not refused")
    void aBookingPastItsLimitLeavesNoMark() {
        UUID prisonerId = UUID.randomUUID();
        prisoner(prisonerId);
        Mockito.when(plugin.playerRecordManager().getOrCreateCriminalRecord(prisonerId))
                .thenReturn(new CompletableFuture<CriminalRecord>());
        // Every wait runs out at once: the record never comes within the limit.
        Mockito.when(database.within(Mockito.any(), Mockito.any()))
                .thenAnswer(_ -> CompletableFuture.failedFuture(new TimeoutException("past the limit")));

        JailResult first = jailing.jailPlayer(entry, "first", 60_000L);
        JailResult second = jailing.jailPlayer(entry, "second", 60_000L);

        Assertions.assertThat(first).isInstanceOf(JailResult.Jailed.class);
        Assertions.assertThat(second).isInstanceOf(JailResult.Jailed.class);
    }

    @Test
    @DisplayName("belongings the property room holds in memory are filed at shutdown though no sentence is left to save")
    void theVaultIsFlushedWithNoSentenceToSave() {
        UUID owner = UUID.randomUUID();
        Player freed = Mockito.mock(Player.class);
        Mockito.when(freed.getUniqueId()).thenReturn(owner);
        Mockito.when(freed.getName()).thenReturn("Freed");
        Mockito.when(freed.isOnline()).thenReturn(true);
        Server server = Mockito.mock(Server.class);
        BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.isEnabled()).thenReturn(true);
        Mockito.when(server.getScheduler()).thenReturn(scheduler);
        Mockito.doAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        }).when(scheduler).runTask(Mockito.any(Plugin.class), Mockito.any(Runnable.class));
        // Freed while away: the row is claimed at their login, they are gone again by the handover,
        // and the write that files it back fails and waits. Only the vault's memory holds it now.
        JailInventoryEntity owed = new JailInventoryEntity(UUID.randomUUID(), owner, "AWAITING_RETURN",
                new byte[] {1}, new byte[] {2}, new byte[] {3}, 1_700_000_000_000L, 1_700_000_600_000L);
        Mockito.doReturn(CompletableFuture.completedFuture(Optional.of(owed)))
                .when(database).query(Mockito.eq(JailInventoryMapper.class), Mockito.any());
        Mockito.doReturn(CompletableFuture.completedFuture(1))
                .when(database).write(Mockito.eq(JailInventoryMapper.class), Mockito.any());
        Mockito.doReturn(CompletableFuture.failedFuture(new IllegalStateException("connection closed")))
                .when(database).update(Mockito.eq(JailInventoryMapper.class), Mockito.any());
        Mockito.when(database.after(Mockito.any())).thenReturn(new CompletableFuture<>());
        Mockito.doReturn(CompletableFuture.completedFuture(null))
                .when(database).batch(Mockito.eq(JailInventoryMapper.class), Mockito.any());
        jailing.inventoryVault().settleOnJoin(freed);

        jailing.saveAllSentencesOnShutdown();

        Mockito.verify(database).batch(Mockito.eq(JailInventoryMapper.class), Mockito.any());
    }

    /** A prisoner who is not online, so nothing is teleported, with every collaborator a booking asks of the plugin. */
    private Player prisoner(UUID prisonerId) {
        Player prisoner = Mockito.mock(Player.class);
        Mockito.when(prisoner.getUniqueId()).thenReturn(prisonerId);
        Mockito.when(prisoner.isOnline()).thenReturn(false);
        Region region = Mockito.mock(Region.class);
        Mockito.when(region.identifier()).thenReturn("jail-1");
        Mockito.when(region.teleportFlagLocation()).thenReturn(Optional.of(Mockito.mock(Location.class)));
        Mockito.when(entry.processed()).thenReturn(prisoner);
        Player officer = Mockito.mock(Player.class);
        Mockito.when(officer.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(entry.officer()).thenReturn(officer);
        Mockito.when(entry.region()).thenReturn(region);
        PermissionsSettings permissions = Mockito.mock(PermissionsSettings.class);
        Mockito.when(permissions.jailedGroups()).thenReturn(List.of());
        Mockito.when(plugin.permissionsConfig()).thenReturn(permissions);
        Mockito.when(plugin.jailNotificationService()).thenReturn(Mockito.mock(JailNotificationService.class));
        Mockito.when(plugin.toolRegistry()).thenReturn(Mockito.mock(ToolRegistry.class));
        return prisoner;
    }

    @Test
    @DisplayName("a record lookup that throws leaves no mark behind, so the next jailing is not refused")
    void aThrownLookupLeavesNoMark() {
        UUID prisonerId = UUID.randomUUID();
        prisoner(prisonerId);
        Mockito.when(plugin.playerRecordManager().getOrCreateCriminalRecord(prisonerId))
                .thenThrow(new IllegalStateException("not loaded"))
                .thenReturn(new CompletableFuture<CriminalRecord>());

        Assertions.assertThatIllegalStateException().isThrownBy(() -> jailing.jailPlayer(entry, "first", 60_000L));

        Assertions.assertThat(jailing.jailPlayer(entry, "second", 60_000L)).isInstanceOf(JailResult.Jailed.class);
    }

    @Test
    @DisplayName("a second officer's recapture of a fugitive whose first is not finished is refused as already serving")
    void aSecondRecaptureIsRefused() {
        UUID prisonerId = UUID.randomUUID();
        prisoner(prisonerId);
        Mockito.when(fugitives.isFugitive(Mockito.any())).thenReturn(true);
        // A fugitive is taken to the solitary cells of the jail.
        Region solitary = Mockito.mock(Region.class);
        ProtectedRegion solitaryRegion = Mockito.mock(ProtectedRegion.class);
        Mockito.when(solitaryRegion.getFlag(Mockito.any())).thenReturn("jail-1");
        Mockito.when(solitary.worldGuardRegion()).thenReturn(solitaryRegion);
        Mockito.when(solitary.teleportFlagLocation()).thenReturn(Optional.of(Mockito.mock(Location.class)));
        Mockito.when(policeRegions.getPoliceRegions(PoliceFlagType.SOLITARY_CONFINEMENT)).thenReturn(List.of(solitary));
        Mockito.when(plugin.policeRegionFlagRegister()).thenReturn(Mockito.mock(PoliceRegionFlagRegistry.class));
        // The escape never ends, so the first recapture is still being written.
        Mockito.when(fugitives.endEscape(prisonerId)).thenReturn(new CompletableFuture<Long>());
        UUID change = UUID.randomUUID();
        jailing.putActiveSentence(prisonerId, new ActiveSentence(new JailHistoryEntity(change, UUID.randomUUID(), "JAIL", 1_700_000_000_000L,
                "actor", "reason", "jail-1", 600_000L, null, "note", 600_000L, 1_700_000_000_000L, false)));
        Mockito.when(plugin.playerRecordManager().getOrCreateCriminalRecord(prisonerId))
                .thenReturn(new CompletableFuture<CriminalRecord>());

        JailResult first = jailing.jailPlayer(entry, "first", 60_000L);
        JailResult second = jailing.jailPlayer(entry, "second", 60_000L);

        Assertions.assertThat(first).isInstanceOf(JailResult.Jailed.class);
        Assertions.assertThat(second).isInstanceOf(JailResult.AlreadyJailed.class);
        Mockito.verify(fugitives, Mockito.times(1)).endEscape(prisonerId);
    }
}
