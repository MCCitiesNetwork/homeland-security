package com.minecraftcitiesnetwork.homelandsecurity.jail.inventory;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * The property room's handling of a row and an inventory, with the database and the server mocked. Writes and delays answer
 * at once unless a test holds them.
 */
class JailInventoryVaultTest {

    private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID JAIL = UUID.fromString("00000000-0000-0000-0000-0000000000b2");
    private static final byte[] STORED = {1, 2, 3};
    private static final byte[] STORED_ARMOR = {4, 5, 6};
    private static final byte[] STORED_OFF_HAND = {7, 8, 9};

    private final Plugin plugin = Mockito.mock(Plugin.class);
    private final Server server = Mockito.mock(Server.class);
    private final BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
    private final HomelandDatabase database = Mockito.mock(HomelandDatabase.class);
    private final JailInventoryMapper mapper = Mockito.mock(JailInventoryMapper.class);
    private final JailNotificationService notifications = Mockito.mock(JailNotificationService.class);
    private final JailingManager jailing = Mockito.mock(JailingManager.class);
    private final JailingSettings settings = Mockito.mock(JailingSettings.class);
    private final Player alice = Mockito.mock(Player.class);
    private final PlayerInventory inventory = Mockito.mock(PlayerInventory.class);
    private final CraftingInventory grid = Mockito.mock(CraftingInventory.class);
    /** What Alice's storage holds: it changes as the vault empties it, as a real inventory does. */
    private final AtomicReference<ItemStack[]> storage = new AtomicReference<>(new ItemStack[36]);
    /** What Alice holds on the cursor, changing the same way. */
    private final AtomicReference<ItemStack> cursor = new AtomicReference<>();

    /** Rows the vault asked to upsert, in order. */
    private final List<JailInventoryEntity> upserts = new ArrayList<>();
    private final AtomicBoolean pluginStopping = new AtomicBoolean();
    private final AtomicBoolean upsertFails = new AtomicBoolean();
    private final AtomicBoolean deleteFails = new AtomicBoolean();
    /** When set, an upsert is answered by this future, so a test can say when it lands. */
    private CompletableFuture<Void> upsertAnswer;
    private CompletableFuture<Void> heldDelay = CompletableFuture.completedFuture(null);
    /** When set, each delay is a future of its own, kept in {@link #delays} in the order asked for. */
    private boolean eachDelayHeld;
    private final List<CompletableFuture<Void>> delays = new ArrayList<>();
    /** When set, a task given to the scheduler is kept in {@link #tasks} and not run. */
    private boolean tasksQueued;
    private final List<Runnable> tasks = new ArrayList<>();
    /** Set when a task was given to the scheduler from inside a step on a concurrent map. */
    private final AtomicBoolean taskAskedInsideAMapStep = new AtomicBoolean();
    private JailInventoryVault vault;

    @BeforeEach
    void wire() {
        Mockito.when(plugin.isEnabled()).thenReturn(true);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(server.getScheduler()).thenReturn(scheduler);
        Mockito.when(settings.confiscateInventoryOnJail()).thenReturn(true);
        Mockito.when(alice.getUniqueId()).thenReturn(ALICE);
        Mockito.when(alice.getName()).thenReturn("Alice");
        Mockito.when(alice.isOnline()).thenReturn(true);
        Mockito.when(alice.getInventory()).thenReturn(inventory);
        Mockito.when(inventory.getStorageContents()).thenAnswer(call -> storage.get());
        Mockito.doAnswer(call -> {
            storage.set(call.getArgument(0));
            return null;
        }).when(inventory).setStorageContents(Mockito.any());
        Mockito.when(inventory.getArmorContents()).thenReturn(new ItemStack[4]);
        ItemStack emptyOffHand = plain(true);
        ItemStack emptyCursor = plain(true);
        Mockito.when(inventory.getItemInOffHand()).thenReturn(emptyOffHand);
        cursor.set(emptyCursor);
        Mockito.when(alice.getItemOnCursor()).thenAnswer(call -> cursor.get());
        Mockito.doAnswer(call -> {
            ItemStack held = call.getArgument(0);
            cursor.set(held == null ? emptyCursor : held);
            return null;
        }).when(alice).setItemOnCursor(Mockito.any());
        InventoryView view = Mockito.mock(InventoryView.class);
        Mockito.when(alice.getOpenInventory()).thenReturn(view);
        Mockito.when(view.getTopInventory()).thenReturn(grid);
        Mockito.when(grid.getMatrix()).thenReturn(new ItemStack[4]);

        Mockito.doAnswer(call -> {
            if (pluginStopping.get()) {
                throw new IllegalPluginAccessException("disabled");
            }
            if (Arrays.stream(Thread.currentThread().getStackTrace()).anyMatch(JailInventoryVaultTest::isMapStep)) {
                taskAskedInsideAMapStep.set(true);
            }
            if (tasksQueued) {
                tasks.add(call.getArgument(1));
                return null;
            }
            call.<Runnable>getArgument(1).run();
            return null;
        }).when(scheduler).runTask(Mockito.any(Plugin.class), Mockito.any(Runnable.class));

        Mockito.doAnswer(call -> CompletableFuture.completedFuture(
                call.<Function<JailInventoryMapper, ?>>getArgument(1).apply(mapper)))
                .when(database).query(Mockito.eq(JailInventoryMapper.class), Mockito.<Function<JailInventoryMapper, Object>>any());
        Mockito.doAnswer(call -> deleteFails.get()
                ? CompletableFuture.failedFuture(new IllegalStateException("connection closed"))
                : CompletableFuture.completedFuture(call.<Function<JailInventoryMapper, ?>>getArgument(1).apply(mapper)))
                .when(database).write(Mockito.eq(JailInventoryMapper.class), Mockito.<Function<JailInventoryMapper, Object>>any());
        Mockito.doAnswer(call -> {
            call.<Consumer<JailInventoryMapper>>getArgument(1).accept(mapper);
            if (upsertAnswer != null) {
                return upsertAnswer;
            }
            return upsertFails.get()
                    ? CompletableFuture.failedFuture(new IllegalStateException("connection closed"))
                    : CompletableFuture.completedFuture(null);
        }).when(database).update(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
        Mockito.doAnswer(call -> {
            call.<Consumer<JailInventoryMapper>>getArgument(1).accept(mapper);
            return CompletableFuture.completedFuture(null);
        }).when(database).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
        Mockito.doAnswer(call -> {
            if (!eachDelayHeld) {
                return heldDelay;
            }
            CompletableFuture<Void> delay = new CompletableFuture<>();
            delays.add(delay);
            return delay;
        }).when(database).after(Mockito.any(Duration.class));
        Mockito.doAnswer(call -> {
            upserts.add(call.getArgument(0));
            return null;
        }).when(mapper).upsert(Mockito.any());

        vault = new JailInventoryVault(plugin, Loggers.quiet("JailInventoryVaultTest"), () -> notifications, () -> jailing,
                () -> settings, database);
    }

    @Test
    @DisplayName("a release write that gives up is dropped, so shutdown cannot file it after the owner collected")
    void failedReleaseWriteIsDropped() {
        JailInventoryEntity held = heldRow();
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(held));
        Mockito.when(server.getPlayer(ALICE)).thenReturn(null);
        upsertFails.set(true);

        vault.release(ALICE).join();
        Assertions.assertThat(upserts).as("every attempt, then given up on").hasSize(3);
        vault.flushPendingWritesOnShutdown();

        Mockito.verify(database, Mockito.never()).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
    }

    @Test
    @DisplayName("a retry of the release write that waits while the owner collects writes nothing")
    void retryAfterCollectingWritesNothing() {
        JailInventoryEntity held = heldRow();
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(held));
        Mockito.when(server.getPlayer(ALICE)).thenReturn(null);
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        upsertFails.set(true);
        heldDelay = new CompletableFuture<>();

        vault.release(ALICE).join();
        Assertions.assertThat(upserts).as("the first attempt").hasSize(1);

        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(mapper.delete(ALICE)).thenReturn(1);
        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.deserializeItemsFromBytes(Mockito.any(byte[].class))).thenReturn(new ItemStack[0]);
            vault.settleOnJoin(alice);
        }
        upsertFails.set(false);
        heldDelay.complete(null);
        vault.flushPendingWritesOnShutdown();

        Assertions.assertThat(upserts).as("nothing after the first attempt").hasSize(1);
        Mockito.verify(database, Mockito.never()).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
    }

    @Test
    @DisplayName("belongings that will not encode stay on the prisoner")
    void takeEncodesBeforeEmptying() {
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        storage.get()[0] = plain(false);

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.serializeItemsAsBytes(Mockito.any(ItemStack[].class)))
                    .thenThrow(new IllegalStateException("cannot encode"));
            vault.confiscate(JAIL, ALICE);
        }

        Mockito.verify(inventory, Mockito.never()).setStorageContents(Mockito.any());
        Mockito.verify(alice, Mockito.never()).setItemOnCursor(Mockito.any());
        Mockito.verify(alice, Mockito.never()).closeInventory();
        Mockito.verify(grid, Mockito.never()).setMatrix(Mockito.any());
        Assertions.assertThat(upserts).isEmpty();
    }

    @Test
    @DisplayName("the cursor and the crafting grid are filed and emptied before the screen closes, so the close drops nothing")
    void takeFilesTheCursorAndTheGridBeforeClosing() {
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        ItemStack onCursor = plain(false);
        ItemStack inGrid = plain(false);
        cursor.set(onCursor);
        Mockito.when(grid.getMatrix()).thenReturn(new ItemStack[]{null, inGrid, null, null});
        List<ItemStack[]> encoded = new ArrayList<>();

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.serializeItemsAsBytes(Mockito.any(ItemStack[].class))).thenAnswer(call -> {
                encoded.add(call.getArgument(0));
                return STORED;
            });
            vault.confiscate(JAIL, ALICE);
        }

        Assertions.assertThat(encoded.get(0)).as("the storage filed").hasSize(38).contains(onCursor, inGrid);
        InOrder order = Mockito.inOrder(alice, grid);
        order.verify(grid).setMatrix(Mockito.argThat(matrix -> matrix.length == 4 && Arrays.stream(matrix).allMatch(item -> item == null)));
        order.verify(alice).setItemOnCursor(null);
        order.verify(alice).closeInventory();
        Assertions.assertThat(upserts).extracting(JailInventoryEntity::status).containsExactly(JailInventoryVault.STATUS_HELD);
    }

    @Test
    @DisplayName("what a work station hands back as its screen closes is filed too, after the rest")
    void takeFilesWhatTheCloseHandsBack() {
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(alice.getOpenInventory().getTopInventory()).thenReturn(Mockito.mock(Inventory.class));
        ItemStack carried = plain(false);
        storage.get()[0] = carried;
        ItemStack onTheAnvil = plain(false);
        Mockito.doAnswer(call -> {
            ItemStack[] handedBack = new ItemStack[36];
            handedBack[0] = onTheAnvil;
            storage.set(handedBack);
            return null;
        }).when(alice).closeInventory();
        List<ItemStack[]> encoded = new ArrayList<>();

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.serializeItemsAsBytes(Mockito.any(ItemStack[].class))).thenAnswer(call -> {
                encoded.add(call.getArgument(0));
                return STORED;
            });
            vault.confiscate(JAIL, ALICE);
        }

        ItemStack[] filed = lastStorageEncoded(encoded);
        Assertions.assertThat(filed).as("the storage filed").hasSize(37).startsWith(carried).endsWith(onTheAnvil);
        Assertions.assertThat(storage.get()).as("what the close handed back").containsOnlyNulls();
        Assertions.assertThat(upserts).extracting(JailInventoryEntity::status).containsExactly(JailInventoryVault.STATUS_HELD);
        Mockito.verify(notifications).notifyBelongingsConfiscated(alice, 2);
    }

    @Test
    @DisplayName("a recaptured fugitive is seized of the cursor, the crafting grid and what the close hands back, before they move")
    void recaptureSeizesWhatTheCloseHandsBack() {
        Mockito.when(settings.forfeitBelongingsOnRecapture()).thenReturn(true);
        ItemStack onCursor = plain(false);
        ItemStack inGrid = plain(false);
        cursor.set(onCursor);
        Mockito.when(grid.getMatrix()).thenReturn(new ItemStack[]{null, inGrid, null, null});
        Mockito.doAnswer(call -> {
            ItemStack[] handedBack = new ItemStack[36];
            handedBack[0] = plain(false);
            storage.set(handedBack);
            return null;
        }).when(alice).closeInventory();

        vault.seizeOnRecapture(alice);

        InOrder order = Mockito.inOrder(alice, grid);
        order.verify(grid).setMatrix(Mockito.argThat(matrix -> Arrays.stream(matrix).allMatch(item -> item == null)));
        order.verify(alice).setItemOnCursor(null);
        order.verify(alice).closeInventory();
        Assertions.assertThat(storage.get()).as("what the close handed back").containsOnlyNulls();
        Mockito.verify(notifications).notifyBelongingsForfeited(alice, 3);
    }

    @Test
    @DisplayName("a prisoner whose only belongings lie in a work station has them filed")
    void takeFilesAWorkStationAlone() {
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(alice.getOpenInventory().getTopInventory()).thenReturn(Mockito.mock(Inventory.class));
        Mockito.doAnswer(call -> {
            ItemStack[] handedBack = new ItemStack[36];
            handedBack[0] = plain(false);
            storage.set(handedBack);
            return null;
        }).when(alice).closeInventory();

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.serializeItemsAsBytes(Mockito.any(ItemStack[].class))).thenReturn(STORED);
            vault.confiscate(JAIL, ALICE);
        }

        Assertions.assertThat(upserts).extracting(JailInventoryEntity::status).containsExactly(JailInventoryVault.STATUS_HELD);
        Mockito.verify(mapper, Mockito.never()).delete(ALICE);
        Mockito.verify(notifications).notifyBelongingsConfiscated(alice, 1);
    }

    @Test
    @DisplayName("what a work station hands back that will not encode stays on the prisoner, and the rest is filed")
    void takeLeavesWhatTheCloseHandsBackWhenItWillNotEncode() {
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(alice.getOpenInventory().getTopInventory()).thenReturn(Mockito.mock(Inventory.class));
        Mockito.when(inventory.addItem(Mockito.any(ItemStack[].class))).thenReturn(new HashMap<>());
        storage.get()[0] = plain(false);
        ItemStack onTheAnvil = plain(false);
        Mockito.doAnswer(call -> {
            ItemStack[] handedBack = new ItemStack[36];
            handedBack[0] = onTheAnvil;
            storage.set(handedBack);
            return null;
        }).when(alice).closeInventory();

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.serializeItemsAsBytes(Mockito.any(ItemStack[].class))).thenAnswer(call -> {
                if (Arrays.asList(call.<ItemStack[]>getArgument(0)).contains(onTheAnvil)) {
                    throw new IllegalStateException("cannot encode");
                }
                return STORED;
            });
            vault.confiscate(JAIL, ALICE);
        }

        Mockito.verify(inventory).addItem(onTheAnvil);
        Assertions.assertThat(upserts).extracting(JailInventoryEntity::status).containsExactly(JailInventoryVault.STATUS_HELD);
        Mockito.verify(notifications).notifyBelongingsConfiscated(alice, 1);
    }

    @Test
    @DisplayName("a claim's retry leaves alone belongings another hand-back filed back after the claim began")
    void claimRetryKeepsALaterFileBack() {
        JailInventoryEntity owed = heldRow().withStatus(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(owed));
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        eachDelayHeld = true;

        // B: the delete fails and waits to try again.
        deleteFails.set(true);
        vault.settleOnJoin(alice);
        // A: takes the row, finds the owner gone, files it back, and that write fails and waits too.
        deleteFails.set(false);
        Mockito.when(mapper.delete(ALICE)).thenReturn(1, 0);
        Mockito.when(server.getPlayer(ALICE)).thenReturn(null);
        upsertFails.set(true);
        vault.settleOnJoin(alice);
        upsertFails.set(false);
        Assertions.assertThat(delays).hasSize(2);

        delays.get(0).complete(null); // B tries again: the row is gone
        delays.get(1).complete(null); // A's file-back tries again

        Assertions.assertThat(upserts).as("the failed file-back, then the one that landed")
                .extracting(JailInventoryEntity::status)
                .containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN, JailInventoryVault.STATUS_AWAITING_RETURN);
    }

    @Test
    @DisplayName("a claim whose delete finds no row writes the file-back it answered for again, so the belongings are not lost")
    void aClaimThatFindsNoRowWritesTheFileBackAgain() {
        Runnable laterClaim = fileBackFailsBehindALaterClaim();
        upsertFails.set(false);

        laterClaim.run(); // R: answers for the file-back, and its delete finds no row
        tasks.forEach(Runnable::run); // R's handover, which has nothing to hand over
        delays.forEach(delay -> delay.complete(null)); // S's file-back's own retry

        Assertions.assertThat(upserts).as("S's file-back that failed, then the one R wrote again, which landed")
                .extracting(JailInventoryEntity::status)
                .containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN, JailInventoryVault.STATUS_AWAITING_RETURN);
        vault.flushPendingWritesOnShutdown();
        Mockito.verify(database, Mockito.never()).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
    }

    @Test
    @DisplayName("a claim whose delete will not go through writes the file-back it answered for again")
    void aClaimThatFailsWritesTheFileBackAgain() {
        Runnable laterClaim = fileBackFailsBehindALaterClaim();
        upsertFails.set(false);
        deleteFails.set(true);

        laterClaim.run();
        delays.get(1).complete(null); // R's second delete
        delays.get(2).complete(null); // R's third, and it gives up
        delays.get(0).complete(null); // S's file-back's own retry

        Assertions.assertThat(upserts).as("S's file-back that failed, then the one R wrote again, which landed")
                .extracting(JailInventoryEntity::status)
                .containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN, JailInventoryVault.STATUS_AWAITING_RETURN);
    }

    @Test
    @DisplayName("a file-back a claim wrote again is tried again by that write alone, so the one before cannot give up first and hand it back")
    void aFileBackWrittenAgainIsNotRetriedBesideIt() {
        Runnable laterClaim = fileBackFailsBehindALaterClaim();

        laterClaim.run(); // R: its delete finds no row, so it writes the file-back again, which fails too
        tasks.forEach(Runnable::run); // R's handover, which has nothing to hand over
        Assertions.assertThat(upserts).as("S's file-back, then the one R wrote again, both failed").hasSize(2);
        Assertions.assertThat(delays).as("S's retry, then the retry of the one R wrote").hasSize(2);

        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        delays.get(0).complete(null); // S's own retry: the entry is no longer its own
        Assertions.assertThat(upserts).as("S's retry wrote nothing").hasSize(2);
        Assertions.assertThat(delays).as("and waits for nothing more").hasSize(2);

        upsertFails.set(false);
        delays.get(1).complete(null); // the retry of the one R wrote, which lands

        Assertions.assertThat(upserts).extracting(JailInventoryEntity::status)
                .containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN, JailInventoryVault.STATUS_AWAITING_RETURN,
                        JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.verify(inventory, Mockito.never().description("filed, so not handed back as well")).setStorageContents(Mockito.any());
        vault.flushPendingWritesOnShutdown();
        Mockito.verify(database, Mockito.never()).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
    }

    @Test
    @DisplayName("a file-back a claim answers for while it waits to try again is filed by the shutdown flush")
    void aClaimStillWaitingAtShutdownLeavesTheFileBackToTheFlush() {
        Runnable laterClaim = fileBackFailsBehindALaterClaim();
        deleteFails.set(true);

        laterClaim.run(); // R's delete fails and waits to try again, which it never does
        vault.flushPendingWritesOnShutdown();

        Assertions.assertThat(upserts).as("S's file-back that failed, then the flush")
                .extracting(JailInventoryEntity::status)
                .containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN, JailInventoryVault.STATUS_AWAITING_RETURN);
    }

    @Test
    @DisplayName("a release's mark is dropped when a claim starts, and not written again: the belongings it marks were collected")
    void aClaimThatFindsNoRowDropsARelease() {
        JailInventoryEntity held = heldRow();
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(held));
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(null);
        eachDelayHeld = true;
        upsertFails.set(true);
        vault.release(ALICE).join(); // the mark fails and waits to try again
        upsertFails.set(false);

        // Somebody else collected the held row before this claim's delete ran.
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(mapper.delete(ALICE)).thenReturn(0);
        vault.settleOnJoin(alice);
        delays.forEach(delay -> delay.complete(null));
        vault.flushPendingWritesOnShutdown();

        Assertions.assertThat(upserts).as("only the mark that failed").hasSize(1);
        Mockito.verify(inventory, Mockito.never()).setStorageContents(Mockito.any());
    }

    @Test
    @DisplayName("a file-back whose write lands after a claim answered for it is neither written again nor flushed")
    void aFileBackThatLandsWhileClaimedIsLetGo() {
        Runnable laterClaim = fileBackFailsBehindALaterClaim();
        upsertFails.set(false);
        upsertAnswer = new CompletableFuture<>();
        delays.get(0).complete(null); // S's file-back tries again, and that write is in flight
        deleteFails.set(true);

        laterClaim.run(); // R answers for the file-back; its delete fails and waits to try again
        upsertAnswer.complete(null); // S's file-back lands
        deleteFails.set(false);
        delays.get(1).complete(null); // R's second delete finds no row
        vault.flushPendingWritesOnShutdown();

        Assertions.assertThat(upserts).as("S's file-back that failed, then the one that landed")
                .extracting(JailInventoryEntity::status)
                .containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN, JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.verify(database, Mockito.never()).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
    }

    /**
     * Claims R and S both read the row. S's delete takes it, its owner has gone, and S files it back,
     * a write that fails and waits to try again ({@code delays.get(0)}). Answers with R, its read back
     * on the main thread and not run yet: its claim will answer for S's file-back.
     */
    private Runnable fileBackFailsBehindALaterClaim() {
        JailInventoryEntity owed = heldRow().withStatus(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(owed));
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        Mockito.when(mapper.delete(ALICE)).thenReturn(1, 0);
        tasksQueued = true;
        eachDelayHeld = true;

        vault.settleOnJoin(alice); // R
        vault.settleOnJoin(alice); // S
        Runnable laterClaim = tasks.get(0);
        Runnable firstClaim = tasks.get(1);
        tasks.clear();

        firstClaim.run();
        Assertions.assertThat(tasks).as("S's handover").hasSize(1);
        Runnable handOver = tasks.removeFirst();
        Mockito.when(server.getPlayer(ALICE)).thenReturn(null);
        upsertFails.set(true);
        handOver.run();
        Assertions.assertThat(delays).as("S's file-back, waiting to try again").hasSize(1);
        return laterClaim;
    }

    @Test
    @DisplayName("belongings claimed for a handover the server never runs are filed by the shutdown flush")
    void handOverDroppedAtShutdownIsFlushed() {
        JailInventoryEntity owed = heldRow().withStatus(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(owed));
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(mapper.delete(ALICE)).thenReturn(1);
        tasksQueued = true;

        vault.settleOnJoin(alice);
        Assertions.assertThat(tasks).as("the row read, back on the main thread").hasSize(1);
        tasks.get(0).run();
        Assertions.assertThat(tasks).as("the handover, queued and never run").hasSize(2);

        vault.flushPendingWritesOnShutdown();

        Assertions.assertThat(upserts).extracting(JailInventoryEntity::status).containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN);
        Assertions.assertThat(upserts.get(0).storageBytes()).isEqualTo(STORED);
        Assertions.assertThat(upserts.get(0).armorBytes()).isEqualTo(STORED_ARMOR);
        Assertions.assertThat(upserts.get(0).offHandBytes()).isEqualTo(STORED_OFF_HAND);
        Mockito.verify(inventory, Mockito.never()).setStorageContents(Mockito.any());
    }

    @Test
    @DisplayName("the shutdown flush lets go of a row it wrote, though the handover filed that row back while it wrote")
    void theFlushLetsGoOfARowFiledBackWhileItWrote() {
        JailInventoryEntity owed = heldRow().withStatus(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(owed));
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        Mockito.when(mapper.delete(ALICE)).thenReturn(1);
        tasksQueued = true;
        eachDelayHeld = true;
        vault.settleOnJoin(alice);
        tasks.removeFirst().run();
        Runnable handOver = tasks.removeFirst();
        // The handover runs while the flush writes: its owner has gone, so it files the same row back
        // as an entry of its own, and that write fails. The flush has written that row.
        Mockito.when(server.getPlayer(ALICE)).thenReturn(null);
        upsertFails.set(true);
        Mockito.doAnswer(call -> {
            call.<Consumer<JailInventoryMapper>>getArgument(1).accept(mapper);
            handOver.run();
            return CompletableFuture.completedFuture(null);
        }).when(database).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());

        vault.flushPendingWritesOnShutdown();
        vault.flushPendingWritesOnShutdown();

        Mockito.verify(database, Mockito.times(1).description("the row was written once, and nothing is held for another round or flush"))
                .batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
    }

    @Test
    @DisplayName("a row filed while the shutdown flush writes is written in another round of it")
    void theFlushStoresWhatArrivedWhileItWrote() {
        UUID later = UUID.randomUUID();
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(null);
        upsertFails.set(true);
        eachDelayHeld = true;
        vault.confiscate(JAIL, ALICE);
        // Somebody else is jailed while the first round writes: a row that round never read.
        Mockito.doAnswer(call -> {
            call.<Consumer<JailInventoryMapper>>getArgument(1).accept(mapper);
            vault.confiscate(JAIL, later);
            return CompletableFuture.completedFuture(null);
        }).doAnswer(call -> {
            call.<Consumer<JailInventoryMapper>>getArgument(1).accept(mapper);
            return CompletableFuture.completedFuture(null);
        }).when(database).batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());

        vault.flushPendingWritesOnShutdown();

        Mockito.verify(database, Mockito.times(2).description("a second round for what arrived during the first"))
                .batch(Mockito.eq(JailInventoryMapper.class), Mockito.<Consumer<JailInventoryMapper>>any());
        Assertions.assertThat(upserts.getLast().playerUniqueIdentifier()).as("the second round wrote the row that arrived")
                .isEqualTo(later);
        Assertions.assertThat(upserts).as("Alice's row at its first attempt and in the first round; the other's at its own and in the second")
                .extracting(JailInventoryEntity::playerUniqueIdentifier).containsExactly(ALICE, ALICE, later, later);
    }

    @Test
    @DisplayName("a retried write that gives up hands back from outside the step on the pending writes")
    void retryGivesUpOutsideTheMapStep() {
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        storage.get()[0] = plain(false);
        upsertFails.set(true);

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.serializeItemsAsBytes(Mockito.any(ItemStack[].class))).thenReturn(STORED);
            items.when(() -> ItemStack.deserializeItemsFromBytes(Mockito.any(byte[].class))).thenReturn(new ItemStack[0]);
            vault.confiscate(JAIL, ALICE);
        }

        Assertions.assertThat(upserts).as("every attempt").hasSize(3);
        Assertions.assertThat(taskAskedInsideAMapStep).as("the hand-back was asked for inside computeIfPresent").isFalse();
        Mockito.verify(notifications).notifyBelongingsConfiscated(alice, 1);
    }

    @Test
    @DisplayName("a release empties the crafting grid and closes the screen before it hands the belongings back")
    void releaseEmptiesTheGridFirst() {
        JailInventoryEntity owed = heldRow().withStatus(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(owed));
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(mapper.delete(ALICE)).thenReturn(1);
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        Mockito.when(inventory.addItem(Mockito.any(ItemStack[].class))).thenReturn(new HashMap<>());
        ItemStack inGrid = plain(false);
        Mockito.when(grid.getMatrix()).thenReturn(new ItemStack[]{null, inGrid, null, null});

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.deserializeItemsFromBytes(Mockito.any(byte[].class))).thenReturn(new ItemStack[0]);
            vault.settleOnJoin(alice);
        }

        InOrder order = Mockito.inOrder(grid, alice, inventory);
        order.verify(grid).setMatrix(Mockito.argThat(matrix -> Arrays.stream(matrix).allMatch(item -> item == null)));
        order.verify(alice).closeInventory();
        order.verify(inventory).addItem(inGrid);
    }

    @Test
    @DisplayName("a row that will not decode is kept, and the player keeps what they carry")
    void restoreDecodesBeforeEmptying() {
        JailInventoryEntity owed = heldRow().withStatus(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(owed));
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(mapper.delete(ALICE)).thenReturn(1);
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());

        try (MockedStatic<ItemStack> items = Mockito.mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.deserializeItemsFromBytes(Mockito.any(byte[].class)))
                    .thenThrow(new IllegalArgumentException("unknown data version"));
            vault.settleOnJoin(alice);
        }

        Mockito.verify(inventory, Mockito.never()).setStorageContents(Mockito.any());
        Assertions.assertThat(upserts).extracting(JailInventoryEntity::playerUniqueIdentifier).containsExactly(ALICE);
        Assertions.assertThat(upserts.get(0).storageBytes()).isEqualTo(STORED);
        Assertions.assertThat(upserts.get(0).armorBytes()).isEqualTo(STORED_ARMOR);
        Assertions.assertThat(upserts.get(0).offHandBytes()).isEqualTo(STORED_OFF_HAND);
        Mockito.verify(notifications).notifyBelongingsHeld(alice);
    }

    @Test
    @DisplayName("a plugin that stops between the claim and the handover files the belongings back")
    void stoppingAfterTheClaimFilesTheRowBack() {
        JailInventoryEntity owed = heldRow().withStatus(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.when(mapper.select(ALICE)).thenReturn(Optional.of(owed));
        Mockito.when(jailing.getRemainingSentenceMs(ALICE)).thenReturn(OptionalLong.empty());
        Mockito.when(server.getPlayer(ALICE)).thenReturn(alice);
        Mockito.when(mapper.delete(ALICE)).thenAnswer(call -> {
            pluginStopping.set(true);
            return 1;
        });

        vault.settleOnJoin(alice);

        Assertions.assertThat(upserts).extracting(JailInventoryEntity::status)
                .containsExactly(JailInventoryVault.STATUS_AWAITING_RETURN);
        Mockito.verify(inventory, Mockito.never()).setStorageContents(Mockito.any());
    }

    private static boolean isMapStep(StackTraceElement frame) {
        return frame.getClassName().equals(ConcurrentHashMap.class.getName()) && frame.getMethodName().startsWith("compute");
    }

    private static JailInventoryEntity heldRow() {
        return new JailInventoryEntity(JAIL, ALICE, JailInventoryVault.STATUS_HELD, STORED, STORED_ARMOR, STORED_OFF_HAND,
                1_700_000_000_000L, null);
    }

    /** The storage of the last row encoded: the one array of a full inventory's length, armour and off hand being shorter. */
    private static ItemStack[] lastStorageEncoded(List<ItemStack[]> encoded) {
        return encoded.stream().filter(array -> array.length >= 36).reduce((earlier, later) -> later).orElseThrow();
    }

    /** An item that is not prison property, empty or not. */
    private static ItemStack plain(boolean empty) {
        ItemStack item = Mockito.mock(ItemStack.class);
        Mockito.when(item.isEmpty()).thenReturn(empty);
        PersistentDataContainer data = Mockito.mock(PersistentDataContainer.class);
        Mockito.when(item.getPersistentDataContainer()).thenReturn(data);
        return item;
    }
}
