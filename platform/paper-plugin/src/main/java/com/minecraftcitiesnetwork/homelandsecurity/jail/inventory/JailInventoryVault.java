package com.minecraftcitiesnetwork.homelandsecurity.jail.inventory;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.util.Contents;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.SentenceSnapshot;
import org.bukkit.entity.Player;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;

/**
 * The property room: what a prisoner was carrying when they were jailed, held until they are freed.
 * <p>
 * <strong>A prisoner has one set of belongings, and the table's primary key is what says so.</strong>
 * Two sets would be two arrangements of the same 36 slots, and there is no honest way to put both
 * back on one player - the release used to write them on in turn, so the second replaced the first
 * and somebody walked out having lost everything they were arrested with. Nothing here reconciles
 * two sets, because nothing may create the second: a fugitive is recaptured into the sentence they
 * ran from rather than a new one, what they were carrying at large never comes in with them, and a
 * confiscation onto a prisoner the room is already holding for is refused outright.
 * <p>
 * A release restores the belongings slot for slot over an emptied inventory: a prisoner leaves with
 * what they arrived with and nothing else, so nothing can be carried out of the jail mine and
 * nothing of theirs can fail to fit.
 * <p>
 * Every method that touches an inventory must be called on the main thread. Writes are retried
 * rather than attempted once: the usual failure is a connection MySQL closed while it sat idle,
 * which the next attempt reconnects. What a retry cannot save is not thrown away - a confiscation
 * that will not store goes back on the prisoner, a release that will not clear says so, and
 * anything still owed at shutdown is written on the way down.
 */
public final class JailInventoryVault {

    /** Sentenced while offline: the row marks the debt, the login collects it. */
    static final @NotNull String STATUS_AWAITING_CONFISCATION = "AWAITING_CONFISCATION";

    /** Taken, and held for the length of the sentence. */
    static final @NotNull String STATUS_HELD = "HELD";

    /** The sentence ended; the belongings are waiting to be handed back. */
    static final @NotNull String STATUS_AWAITING_RETURN = "AWAITING_RETURN";

    /** Attempts at a single write or claim before the vault stops waiting for the database. */
    private static final int DATABASE_ATTEMPTS = 3;

    /** Time between those attempts. Long enough for a dropped connection to be replaced. */
    private static final @NotNull Duration RETRY_DELAY = Duration.ofSeconds(1);

    /** How many times the shutdown flush writes what is held, when more arrives while it writes. */
    private static final int SHUTDOWN_FLUSH_ROUNDS = 3;

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<JailNotificationService> jailNotificationService;
    private final @NotNull Supplier<JailingManager> jailingManager;
    private final @NotNull Supplier<JailingSettings> jailingConfig;
    private final @NotNull HomelandDatabase database;

    /**
     * Rows the vault holds in memory because the database does not have them yet, by owner, with
     * which of the reasons it is ({@link Stage}).
     * <p>
     * The shutdown flush files every one. A prisoner has one set of belongings, so an owner has at
     * most one entry.
     */
    private final @NotNull Map<UUID, Unstored> unstored = new ConcurrentHashMap<>();

    /** Why the database does not have a row yet, which also says what becomes of it. */
    enum Stage {
        /**
         * Belongings taken off the prisoner, or filed back, and not written yet: this is the only copy.
         * The inventory is emptied the moment they are searched - waiting for the write would leave a
         * gap in which they could hand everything to somebody outside the gate. Leaves when the write
         * lands. A write that gives up hands the belongings back to their owner. A claim that starts
         * meanwhile makes it {@link #CLAIMED}.
         */
        FILE_PENDING,
        /**
         * A release's mark of a held row as owed, not written yet. The database still holds the
         * belongings, as HELD, which a login of somebody not serving already treats as owed. So a
         * write that gives up is dropped, and so is the mark when a claim starts.
         */
        MARK_PENDING,
        /**
         * A file pending when a claim began, which the claim answers for: written after the claim's
         * delete it would hand the same belongings over a second time, so it is not retried. Written at
         * shutdown all the same ({@link #flushPendingWritesOnShutdown}), where it is the only copy left. Leaves
         * when its write lands after all, or the claim takes the row. Pending again when the claim
         * does not take it, since nothing was handed over in its place.
         */
        CLAIMED,
        /**
         * Claimed: the row is deleted and the items have not moved yet. Leaves when the handover
         * runs. A claim that starts meanwhile leaves it alone.
         */
        IN_HAND_OVER
    }

    /**
     * One owner's row that the database does not have, and why.
     * <p>
     * A class and not a record, so that two entries are equal only when they are the same one. The
     * map's {@code remove(owner, entry)} and {@code replace(owner, entry, next)} then act only on the
     * entry they were given: a claim that did not take a row files the same row again in the same
     * stage, as an entry of its own with a write of its own, and by value the two would be one.
     */
    static final class Unstored {
        private final @NotNull Stage stage;
        private final @NotNull JailInventoryEntity row;

        Unstored(@NotNull Stage stage, @NotNull JailInventoryEntity row) {
            this.stage = stage;
            this.row = row;
        }

        @NotNull Stage stage() {
            return stage;
        }

        @NotNull JailInventoryEntity row() {
            return row;
        }

        /** The same row in {@code next}, as another entry. */
        @NotNull Unstored in(@NotNull Stage next) {
            return new Unstored(next, row);
        }
    }

    public JailInventoryVault(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<JailNotificationService> jailNotificationService,
            @NotNull Supplier<JailingManager> jailingManager, @NotNull Supplier<JailingSettings> jailingConfig, @NotNull HomelandDatabase database) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.jailNotificationService = jailNotificationService;
        this.jailingManager = jailingManager;
        this.jailingConfig = jailingConfig;
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Takes what a prisoner is carrying as their sentence begins.
     * <p>
     * Refused outright if the property room is already holding for them. That should not be
     * reachable - a fugitive resumes their sentence rather than starting a second one - but if a
     * failed release ever leaves belongings behind, a prisoner serving with their own things is a
     * visible, reversible wrong, and merging the two sets is not.
     * <p>
     * A prisoner who is not here to be searched - sentenced in absentia - leaves a marked row
     * behind instead, and is searched the moment they log in.
     *
     * @param jailInstanceUniqueIdentifier the jailing taking them, i.e. the {@code JAIL} row's identifier
     * @param prisonerUniqueIdentifier     the prisoner being searched
     */
    public void confiscate(@NotNull UUID jailInstanceUniqueIdentifier, @NotNull UUID prisonerUniqueIdentifier) {
        if (!isEnabled()) {
            return;
        }

        // Costs a tick or two before the search happens, because whether to search at all is a
        // question only the database can answer.
        withRowOnMainThread(prisonerUniqueIdentifier, prisonerUniqueIdentifier.toString(), existing -> {
                    if (existing.isPresent() || unstored.containsKey(prisonerUniqueIdentifier)) {
                        StyledLog.entry("Jail", "Refused to confiscate onto belongings already held")
                                .field("prisoner", prisonerUniqueIdentifier)
                                .field("jailing", jailInstanceUniqueIdentifier)
                                .field("outcome", "they serve with what they are carrying; the held belongings are untouched")
                                .warn(logger);
                        return;
                    }

                    Player prisoner = plugin.getServer().getPlayer(prisonerUniqueIdentifier);
                    if (prisoner == null || !prisoner.isOnline()) {
                        persist(JailInventoryEntity.marker(
                                jailInstanceUniqueIdentifier, prisonerUniqueIdentifier, STATUS_AWAITING_CONFISCATION));
                        return;
                    }

                    take(jailInstanceUniqueIdentifier, prisoner);
                });
    }

    /**
     * Empties a recaptured fugitive at the point of capture, filing nothing.
     * <p>
     * Their belongings are already in the property room, taken when they were first jailed, and the
     * sentence they ran from is the one they are going back to serve. What they picked up while at
     * large does not join it - one prisoner, one set - so it never comes into the cell: destroyed,
     * or dropped where they were caught, per {@code forfeit-belongings-on-recapture}.
     * <p>
     * Main thread, and before they are moved, so a drop lands where the capture happened. Their screen is closed here
     * too, after they are emptied, and what the close hands back is seized with the rest: closed later, by the move,
     * it would hand a crafting grid or a work station's contents back into the cell.
     *
     * @param prisoner the recaptured fugitive
     */
    public void seizeOnRecapture(@NotNull Player prisoner) {
        if (!isEnabled()) {
            return;
        }

        List<ItemStack> seized = strip(prisoner);
        if (seized.isEmpty()) {
            return;
        }

        if (!forfeitOnRecapture()) {
            dropWhatDidNotFit(prisoner, seized);
        }

        jailNotificationService.get().notifyBelongingsForfeited(prisoner, seized.size());
    }

    /**
     * Ends the vault's hold on this prisoner's belongings, whichever way their sentence ended.
     * Belongings owed to somebody who is online are handed back at once; anybody else collects on
     * their next login.
     *
     * @param prisonerUniqueIdentifier the freed prisoner
     * @return a future completing once the row has been marked or cleared
     */
    public @NotNull CompletableFuture<Void> release(@NotNull UUID prisonerUniqueIdentifier) {
        return withRowOnMainThread(prisonerUniqueIdentifier, prisonerUniqueIdentifier.toString(), row -> {
                    if (row.isEmpty()) {
                        return;
                    }
                    if (STATUS_AWAITING_CONFISCATION.equals(row.get().status())) {
                        // Freed before they ever logged in to be searched: nothing was taken, so
                        // there is nothing to owe them.
                        delete(prisonerUniqueIdentifier);
                        return;
                    }

                    JailInventoryEntity owed = row.get()
                            .withStatus(STATUS_AWAITING_RETURN)
                            .withReleasedAtEpochMs(System.currentTimeMillis());

                    Player owner = plugin.getServer().getPlayer(prisonerUniqueIdentifier);
                    if (owner == null || !owner.isOnline()) {
                        // Nothing is going to move, so nothing needs claiming. Marking the row owed
                        // is one write; claiming it would be a delete and a re-insert of the same
                        // blobs, to end where it started. A write that gives up is dropped: the row
                        // is still HELD, which a login of somebody not serving already treats as owed.
                        persistMark(owed);
                        return;
                    }

                    handBack(owner, owed);
                });
    }

    /**
     * Settles the vault's outstanding business with a player who just logged in: collects a
     * confiscation their absence postponed, and hands back anything their release could not.
     * <p>
     * This is what makes the two offline cases safe. Nothing is handed to somebody still serving -
     * their belongings wait until that sentence ends too.
     *
     * @param player the player who joined
     */
    public void settleOnJoin(@NotNull Player player) {
        withRowOnMainThread(player.getUniqueId(), player.getName(), row -> {
                    if (!player.isOnline() || row.isEmpty()) {
                        return; // gone again before the read came back; their next login retries
                    }
                    settleRowOnJoin(player, row.get());
                });
    }

    /**
     * Acts on the row at login: collect what the sentence is still owed, or hand back what the
     * release could not.
     */
    private void settleRowOnJoin(@NotNull Player player, @NotNull JailInventoryEntity row) {
        boolean serving = jailingManager.get()
                .getRemainingSentenceMs(player.getUniqueId())
                .orElse(0L) > 0L;

        if (STATUS_AWAITING_CONFISCATION.equals(row.status())) {
            Optional<UUID> currentJailing = jailingManager.get()
                    .getActiveSentence(player.getUniqueId())
                    .map(SentenceSnapshot::changeUuid);

            if (serving && isEnabled() && currentJailing.filter(row.jailChangeUuid()::equals).isPresent()) {
                take(row.jailChangeUuid(), player);
            } else {
                // The sentence that was owed this search is over - or confiscation has since been
                // switched off - so the debt goes with it.
                delete(player.getUniqueId());
            }
            return;
        }

        // Anything else the vault still holds for somebody who is not serving is theirs to take
        // back. That covers the ordinary case - freed while they were away - and self-heals a
        // release whose write never landed, which would otherwise leave belongings held forever.
        // Either way this is their first login since they walked out, so what they are carrying is
        // still jail property and goes the same way it would have at the gate.
        if (!serving) {
            handBack(player, row);
        }
    }

    /**
     * Empties a prisoner's inventory into the vault. Nothing on them means no row at all, so a
     * release later has nothing to look for.
     */
    private void take(@NotNull UUID jailInstanceUniqueIdentifier, @NotNull Player prisoner) {
        Carried before = carried(prisoner);
        int carriedCount = before.items().size();

        // Encoded before the inventory is emptied: a stack that will not encode leaves the prisoner
        // holding what they had, which is a visible wrong, and nothing is lost.
        Optional<JailInventoryEntity> searched = carriedCount > 0
                ? encode(jailInstanceUniqueIdentifier, prisoner, before.storage(), before.armor(), before.offHand())
                : Optional.empty();
        if (carriedCount > 0 && searched.isEmpty()) {
            return;
        }

        // The search happens either way: a prisoner carrying nothing but prison property must still be emptied.
        Optional<Filed> filed = emptyAndFile(jailInstanceUniqueIdentifier, prisoner, before, searched);
        if (filed.isEmpty()) {
            // Nothing of theirs: any marker row left by an in-absentia sentencing has served its purpose, and a
            // release has nothing to look for.
            delete(prisoner.getUniqueId());
            return;
        }

        persist(filed.get().row());
        jailNotificationService.get().notifyBelongingsConfiscated(prisoner, filed.get().count());
    }

    /** The row filing a prisoner's belongings, and how many items it holds. */
    private record Filed(@NotNull JailInventoryEntity row, int count) {
    }

    /**
     * Empties the prisoner and closes their screen, then files what the close handed back past what they carried. What
     * the close handed back that will not encode stays on the prisoner, as what they carried does when it will not.
     *
     * @param before   what they carried before they were emptied
     * @param searched the row filing that, or empty when they carried nothing
     * @return the row to file, or empty when nothing of theirs was taken
     */
    private @NotNull Optional<Filed> emptyAndFile(@NotNull UUID jailInstanceUniqueIdentifier, @NotNull Player prisoner,
            @NotNull Carried before, @NotNull Optional<JailInventoryEntity> searched) {
        int carriedCount = before.items().size();
        List<ItemStack> handedBack = emptyAndCloseHandingBack(prisoner);
        if (handedBack.isEmpty()) {
            return searched.map(row -> new Filed(row, carriedCount));
        }
        Optional<JailInventoryEntity> withHandedBack = encode(jailInstanceUniqueIdentifier, prisoner,
                Stream.concat(before.storage().stream(), handedBack.stream()).toList(), before.armor(), before.offHand());
        if (withHandedBack.isEmpty()) {
            // Only what the close handed back is new since the first encode, so that is what stays on the prisoner.
            dropWhatDidNotFit(prisoner, prisoner.getInventory().addItem(handedBack.toArray(ItemStack[]::new)).values());
            return searched.map(row -> new Filed(row, carriedCount));
        }
        return withHandedBack.map(row -> new Filed(row, carriedCount + handedBack.size()));
    }

    /** The row filing these belongings, or empty, with the failure logged, when one of them will not encode. */
    private @NotNull Optional<JailInventoryEntity> encode(@NotNull UUID jailInstanceUniqueIdentifier, @NotNull Player prisoner,
            @NotNull List<ItemStack> storage, ItemStack @NotNull [] armor, @NotNull ItemStack offHand) {
        try {
            return Optional.of(new JailInventoryEntity(
                    jailInstanceUniqueIdentifier,
                    prisoner.getUniqueId(),
                    STATUS_HELD,
                    ItemStack.serializeItemsAsBytes(storage.toArray(ItemStack[]::new)),
                    ItemStack.serializeItemsAsBytes(armor),
                    ItemStack.serializeItemsAsBytes(new ItemStack[]{offHand}),
                    System.currentTimeMillis(),
                    null));
        } catch (RuntimeException cannotEncode) {
            logFailure("encode the belongings of " + prisoner.getName(), cannotEncode);
            return Optional.empty();
        }
    }

    /**
     * What a prisoner carries that is not prison property, read without moving anything.
     *
     * @param storage the storage slots in order, an empty slot kept as null so each item can go back where it was, then
     *                the cursor and a crafting grid past the last slot, which come back wherever there is room. Read
     *                here, not left to the close, which would drop what does not fit in the cell
     * @param armor   the armor slots, an empty one kept as null
     * @param offHand the off hand, the empty stack when it holds nothing of theirs
     */
    private record Carried(@NotNull List<ItemStack> storage, ItemStack @NotNull [] armor, @NotNull ItemStack offHand) {
        /** Every real item, in a new list the caller may add to. */
        @NotNull List<ItemStack> items() {
            List<ItemStack> items = new ArrayList<>();
            collectFrom(items, storage.toArray(ItemStack[]::new), 0);
            collectFrom(items, armor, 0);
            collectFrom(items, new ItemStack[]{offHand}, 0);
            return items;
        }
    }

    /** Everything a prisoner carries that is not prison property, the crafting grid included. */
    private @NotNull Carried carried(@NotNull Player prisoner) {
        Carried held = carriedOutsideTheGrid(prisoner);
        List<ItemStack> storage = Stream.concat(held.storage().stream(), inTheCraftingGrid(prisoner).stream()).toList();
        return new Carried(storage, held.armor(), held.offHand());
    }

    /** What the player's own inventory holds that is not prison property, and the cursor, but not a crafting grid. */
    private @NotNull Carried carriedOutsideTheGrid(@NotNull Player prisoner) {
        PlayerInventory inventory = prisoner.getInventory();
        List<ItemStack> storage = new ArrayList<>(Arrays.asList(dropJailProperty(Contents.storage(inventory))));
        collectFrom(storage, dropJailProperty(new ItemStack[]{prisoner.getItemOnCursor()}), 0);
        ItemStack offHand = JailProperty.isStamped(inventory.getItemInOffHand())
                ? ItemStack.empty()
                : inventory.getItemInOffHand();
        return new Carried(Collections.unmodifiableList(storage), dropJailProperty(Contents.armor(inventory)), offHand);
    }

    /**
     * Takes everything a prisoner has that is not prison property, the crafting grid and what the close of their screen
     * hands back included, and leaves them empty with their screen closed. Answers with what came off.
     */
    private @NotNull List<ItemStack> strip(@NotNull Player prisoner) {
        List<ItemStack> taken = carried(prisoner).items();
        taken.addAll(emptyAndCloseHandingBack(prisoner));
        return taken;
    }

    /**
     * Empties the prisoner, the cursor and a crafting grid included, then closes their screen, and answers with what the
     * close handed back, prison property left out. Emptied first, the close has nothing of theirs to hand back but what
     * a work station held, such as an anvil, a grindstone or an enchanting table, and nothing to drop. That lands in the
     * emptied inventory and is taken from there.
     */
    private @NotNull List<ItemStack> emptyAndCloseHandingBack(@NotNull Player prisoner) {
        craftingGrid(prisoner).ifPresent(grid -> grid.setMatrix(new ItemStack[Contents.matrix(grid).length]));
        clearInventory(prisoner);
        prisoner.closeInventory();
        return emptyInventory(prisoner);
    }

    /** What lies in the crafting grid of the player's screen that is not prison property, read without moving it. */
    private @NotNull List<ItemStack> inTheCraftingGrid(@NotNull Player player) {
        List<ItemStack> items = new ArrayList<>();
        craftingGrid(player).ifPresent(grid -> collectFrom(items, dropJailProperty(Contents.matrix(grid)), 0));
        return items;
    }

    /**
     * The crafting grid of the screen the player has open: their own 2x2, or a crafting table's. The result slot is left
     * out, being only a preview of what the grid makes. Any other screen's contents are not the player's.
     */
    private static @NotNull Optional<CraftingInventory> craftingGrid(@NotNull Player player) {
        return player.getOpenInventory().getTopInventory() instanceof CraftingInventory grid ? Optional.of(grid) : Optional.empty();
    }

    /**
     * Puts a prisoner's belongings back on them.
     * <p>
     * The vault lets go of the row <em>before</em> the items move, and hands anything over only
     * when that delete actually removed a row. The delete is the claim: two attempts at once, or a
     * write that fails after a handover, would otherwise hand the same belongings over twice.
     * <p>
     * A delete that will not go through after every retry leaves the belongings exactly where they
     * were, and the prisoner is told so. They are offered again on the next login.
     */
    private void handBack(@NotNull Player expectedOwner, @NotNull JailInventoryEntity owed) {
        UUID ownerUniqueIdentifier = expectedOwner.getUniqueId();
        JailInventoryEntity filed = owed.withStatus(STATUS_AWAITING_RETURN);
        claim(ownerUniqueIdentifier)
                .thenAccept(claimed -> {
                    if (claimed == Claim.TAKEN) {
                        // The row is gone and the items have not moved: held here until the handover runs,
                        // so a shutdown that drops the task still files them.
                        unstored.put(ownerUniqueIdentifier, new Unstored(Stage.IN_HAND_OVER, filed));
                    }
                    try {
                        plugin.getServer().getScheduler().runTask(plugin, () -> handOver(ownerUniqueIdentifier, filed, claimed));
                    } catch (IllegalPluginAccessException stopping) {
                        // The plugin is going down between the delete and the handover. The row is gone,
                        // so it is filed back, or nothing would ever restore them.
                        if (claimed == Claim.TAKEN) {
                            persist(filed);
                        }
                    }
                });
    }

    /** @param owed the belongings, as they are filed back when they cannot be handed over */
    private void handOver(@NotNull UUID ownerUniqueIdentifier, @NotNull JailInventoryEntity owed, @NotNull Claim claimed) {
        leave(ownerUniqueIdentifier, Stage.IN_HAND_OVER, owed);
        Player owner = plugin.getServer().getPlayer(ownerUniqueIdentifier);

        if (claimed == Claim.ALREADY_GONE) {
            return; // somebody else got there first; the belongings are already theirs
        }
        if (claimed == Claim.FAILED) {
            // Nothing is lost - the row is still there and the next login retries -
            // but an empty inventory and no explanation reads exactly like theft.
            if (owner != null && owner.isOnline()) {
                jailNotificationService.get().notifyBelongingsHeld(owner);
            }
            return;
        }

        if (owner == null || !owner.isOnline()) {
            persist(owed); // gone again: file it back
            return;
        }

        OptionalInt returned = restore(owner, owed);
        if (returned.isEmpty()) {
            // The row will not decode. The claim deleted it, so it goes back as it was, and the
            // player keeps what they carry.
            persist(owed);
            jailNotificationService.get().notifyBelongingsHeld(owner);
            return;
        }
        jailNotificationService.get().notifyBelongingsReturned(owner, returned.getAsInt());
    }

    /**
     * Puts a prisoner back exactly as they were booked in: every stack in the slot it came out of.
     * <p>
     * The prison's own property goes no further than the gate - ore out of the jail mine included,
     * so a sentence is never a way to earn - and that is decided by the stamp, not by emptying them.
     * Anything unstamped they are holding is theirs and stays theirs, fitted back in around the
     * belongings coming out of the room. A prisoner ordinarily arrives at this moment carrying
     * nothing but prison property, so ordinarily there is nothing to fit; the exception is one the
     * vault refused to search, and destroying what such a prisoner owns would be the very thing
     * this class exists to prevent.
     */
    private @NotNull OptionalInt restore(@NotNull Player owner, @NotNull JailInventoryEntity owed) {
        // Decoded before anything moves: the claim already deleted the row, so a blob that will not
        // decode must not cost the player what they carry as well.
        Optional<StoredBelongings> stored = decode(owed);
        if (stored.isEmpty()) {
            return OptionalInt.empty();
        }

        PlayerInventory inventory = owner.getInventory();
        int storageSize = Contents.storage(inventory).length;
        int armorSize = Contents.armor(inventory).length;

        // The same search a confiscation runs, and for the same reason: the stamp decides what
        // stays in the prison, so whatever comes off here unstamped is theirs and goes back on. The
        // crafting grid and their screen too: left open, stamped property in the grid would leave
        // with them, and closing it later would push the grid into the inventory just filled.
        List<ItemStack> theirsAlready = strip(owner);

        RestorePlan plan = planRestore(stored.get(), storageSize, armorSize);

        // Counted off the plan rather than the blobs: the same stacks, without deserializing all
        // three a second time to say how many there were.
        int returned = countItems(plan.storage()) + countItems(plan.armor())
                + (plan.offHand().filter(item -> !item.isEmpty()).isPresent() ? 1 : 0)
                + plan.overflow().size();

        inventory.setStorageContents(plan.storage());
        inventory.setArmorContents(plan.armor());
        inventory.setItemInOffHand(plan.offHand().orElse(null));

        List<ItemStack> toFitIn = new ArrayList<>(plan.overflow());
        toFitIn.addAll(theirsAlready);

        for (ItemStack item : toFitIn) {
            dropWhatDidNotFit(owner, inventory.addItem(item).values());
        }

        return OptionalInt.of(returned);
    }

    private @NotNull Optional<StoredBelongings> decode(@NotNull JailInventoryEntity row) {
        try {
            return Optional.of(new StoredBelongings(
                    deserialize(row.storageBytesOrEmpty()),
                    deserialize(row.armorBytesOrEmpty()),
                    deserialize(row.offHandBytesOrEmpty())));
        } catch (RuntimeException undecodable) {
            logFailure("decode the belongings of " + row.playerUniqueIdentifier(), undecodable);
            return Optional.empty();
        }
    }

    private static void dropWhatDidNotFit(@NotNull Player owner, @NotNull Collection<ItemStack> leftovers) {
        // Every slot is spoken for and there is still something left. Dropping it is the
        // only place left to put it, and losing it is not an option the vault has.
        leftovers.forEach(leftover -> owner.getWorld().dropItemNaturally(Positions.of(owner), leftover));
    }

    /** One prisoner's belongings, as the three arrays they were filed as. */
    record StoredBelongings(ItemStack @NotNull [] storage, ItemStack @NotNull [] armor, ItemStack @NotNull [] offHand) {
    }

    /**
     * Where everything goes: the three arrays to write, and the items with no slot of their own,
     * which are fitted in wherever there is room.
     *
     * @param offHand what goes in the off hand; empty when the off hand is left empty
     */
    record RestorePlan(
            ItemStack @NotNull [] storage,
            ItemStack @NotNull [] armor,
            @NotNull Optional<ItemStack> offHand,
            @NotNull List<ItemStack> overflow
    ) {
    }

    /**
     * Works out where every item goes before anything moves.
     * <p>
     * Everything that has a slot goes back to it. The stack a prisoner had on the cursor, and what lay
     * in a crafting grid or a work station, ride past the last real slot when they are taken (see {@link #take}), and anything filed beyond the size of
     * an inventory - belongings taken on a server whose slot count has since changed - is in the
     * same position: no slot of its own, so it comes back as overflow rather than being dropped
     * from the plan.
     */
    static @NotNull RestorePlan planRestore(@NotNull StoredBelongings belongings, int storageSize, int armorSize) {
        List<ItemStack> overflow = new ArrayList<>();
        collectFrom(overflow, belongings.storage(), storageSize);
        collectFrom(overflow, belongings.armor(), armorSize);
        collectFrom(overflow, belongings.offHand(), 1);

        ItemStack[] offHand = belongings.offHand();
        return new RestorePlan(
                Arrays.copyOf(belongings.storage(), storageSize),
                Arrays.copyOf(belongings.armor(), armorSize),
                offHand.length > 0 ? Optional.ofNullable(offHand[0]) : Optional.empty(),
                overflow);
    }

    /** Everything in an array from {@code from} onwards that is a real item. */
    private static void collectFrom(@NotNull List<ItemStack> destination, ItemStack @NotNull [] items, int from) {
        for (int slot = from; slot < items.length; slot++) {
            if (items[slot] != null && !items[slot].isEmpty()) {
                destination.add(items[slot]);
            }
        }
    }

    /**
     * Strips a player of everything that is not prison property and answers with what came off.
     * Prison property is emptied out too but never returned here: it goes no further than the gate.
     */
    private @NotNull List<ItemStack> emptyInventory(@NotNull Player prisoner) {
        List<ItemStack> taken = carriedOutsideTheGrid(prisoner).items();
        clearInventory(prisoner);
        return taken;
    }

    private static void clearInventory(@NotNull Player prisoner) {
        PlayerInventory inventory = prisoner.getInventory();
        inventory.setStorageContents(new ItemStack[Contents.storage(inventory).length]);
        inventory.setArmorContents(new ItemStack[Contents.armor(inventory).length]);
        inventory.setItemInOffHand(null);
        prisoner.setItemOnCursor(null);
    }

    /**
     * A copy of an array with the prison's own property left out - it goes no further than the
     * gate.
     */
    private ItemStack @NotNull [] dropJailProperty(ItemStack @NotNull [] items) {
        ItemStack[] kept = new ItemStack[items.length];
        for (int slot = 0; slot < items.length; slot++) {
            kept[slot] = items[slot] != null && JailProperty.isStamped(items[slot]) ? null : items[slot];
        }
        return kept;
    }

    private static ItemStack @NotNull [] deserialize(byte @NotNull [] bytes) {
        if (bytes.length == 0) {
            return new ItemStack[0];
        }
        return ItemStack.deserializeItemsFromBytes(bytes);
    }

    private static int countItems(ItemStack @NotNull [] items) {
        int count = 0;
        for (ItemStack item : items) {
            if (item != null && !item.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Reads the row and hands it to {@code body} on the main thread, because everything the vault
     * does with one touches an inventory. A read that fails is logged and nothing else happens: the
     * row is untouched, and the owner's next login tries again.
     */
    private @NotNull CompletableFuture<Void> withRowOnMainThread(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull String describeOwner,
            @NotNull Consumer<Optional<JailInventoryEntity>> body
    ) {
        return database.query(JailInventoryMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                .thenAccept(row -> plugin.getServer().getScheduler().runTask(plugin, () -> body.accept(row)))
                .exceptionally(throwable -> {
                    logFailure("read the property room of " + describeOwner, throwable);
                    return null;
                });
    }

    /** What became of an attempt to take the row out of the database before moving the items. */
    private enum Claim {
        /** This attempt removed the row, so these belongings are ours to hand over. */
        TAKEN,
        /** The row was not there. Somebody else already handed them over. */
        ALREADY_GONE,
        /** The database would not answer. The row, and the belongings, are untouched. */
        FAILED
    }

    /**
     * Takes the row out of the database, which is what claims the belongings.
     * <p>
     * Retried, because the delete is idempotent - only the attempt that actually removes a row
     * hands anything over, so a second go cannot hand the same belongings over twice - and because
     * the usual failure is a connection MySQL closed while it sat idle, which the next attempt
     * replaces.
     * <p>
     * Whatever write was still waiting for this player when the claim began is answered for by it
     * (see {@link Stage#CLAIMED}). That is done once, here, and not by each retry: a row filed back
     * after the claim began, by another hand-back whose owner had gone, is not in the database, and
     * answering for it would lose it.
     */
    private @NotNull CompletableFuture<Claim> claim(@NotNull UUID playerUniqueIdentifier) {
        Optional<Unstored> answeredFor = answerForPendingWrite(playerUniqueIdentifier);
        return attemptClaim(playerUniqueIdentifier, DATABASE_ATTEMPTS).thenApply(claimed -> {
            answeredFor.ifPresent(answered -> settleAnswered(answered, claimed));
            return claimed;
        });
    }

    /**
     * Marks the owner's pending write as answered for by a claim, and answers with the entry when it did.
     * A file becomes {@link Stage#CLAIMED}; a mark is dropped, since the claim decides what becomes of
     * the held row. Done on the map, so a retry cannot ask for its write between the check and the change.
     */
    private @NotNull Optional<Unstored> answerForPendingWrite(@NotNull UUID owner) {
        Unstored held = unstored.get(owner);
        if (held == null) {
            return Optional.empty();
        }
        return switch (held.stage()) {
            case FILE_PENDING -> {
                Unstored claimed = held.in(Stage.CLAIMED);
                yield unstored.replace(owner, held, claimed) ? Optional.of(claimed) : Optional.empty();
            }
            case MARK_PENDING -> {
                unstored.remove(owner, held);
                yield Optional.empty();
            }
            case CLAIMED, IN_HAND_OVER -> Optional.empty();
        };
    }

    /**
     * What becomes of a file a claim answered for, once the claim is answered. A claim that took the
     * row lets it go. One whose delete found no row, or would not go through, handed nothing over in
     * its place, so it is pending again and asked again, since its own retry stopped when it was claimed.
     * <p>
     * Neither touches an entry that is no longer this one: a write that landed meanwhile has taken it
     * out, and a newer row filed since has replaced it.
     */
    private void settleAnswered(@NotNull Unstored answered, @NotNull Claim claimed) {
        UUID owner = answered.row().playerUniqueIdentifier();
        if (claimed == Claim.TAKEN) {
            unstored.remove(owner, answered);
            return;
        }
        Unstored pendingAgain = answered.in(Stage.FILE_PENDING);
        if (unstored.replace(owner, answered, pendingAgain)) {
            write(pendingAgain, DATABASE_ATTEMPTS);
        }
    }

    private @NotNull CompletableFuture<Claim> attemptClaim(@NotNull UUID playerUniqueIdentifier, int attemptsLeft) {
        CompletableFuture<Claim> outcome = new CompletableFuture<>();
        database.write(JailInventoryMapper.class, mapper -> mapper.delete(playerUniqueIdentifier))
                .whenComplete((removed, throwable) -> {
                    if (throwable == null) {
                        outcome.complete(removed > 0 ? Claim.TAKEN : Claim.ALREADY_GONE);
                        return;
                    }
                    retryLater(attemptsLeft,
                            () -> attemptClaim(playerUniqueIdentifier, attemptsLeft - 1).thenAccept(outcome::complete),
                            () -> {
                                logFailure("release the belongings of " + playerUniqueIdentifier, throwable);
                                outcome.complete(Claim.FAILED);
                            });
                });
        return outcome;
    }

    /** Files belongings the database does not otherwise have, handing them back if every write fails. */
    private void persist(@NotNull JailInventoryEntity row) {
        persist(new Unstored(Stage.FILE_PENDING, row));
    }

    /** Marks a held row as owed. The database still holds the belongings, so a write that gives up is dropped. */
    private void persistMark(@NotNull JailInventoryEntity owed) {
        persist(new Unstored(Stage.MARK_PENDING, owed));
    }

    private void persist(@NotNull Unstored pending) {
        unstored.put(pending.row().playerUniqueIdentifier(), pending);
        write(pending, DATABASE_ATTEMPTS);
    }

    /**
     * Stores a row, holding it in memory until the database accepts it.
     * <p>
     * A confiscation empties the prisoner before this runs, so a write that simply failed would
     * destroy what it was meant to protect. Retried, then given back, then written on the way down:
     * the belongings only stop existing if the server is killed outright. A retry writes only while
     * its row is still the pending one: a claim answers for it, or a newer row replaces it, and a
     * write after that would put back a row somebody already collected.
     */
    private void write(@NotNull Unstored pending, int attemptsLeft) {
        followWrite(upsert(pending.row()), pending, attemptsLeft);
    }

    private @NotNull CompletableFuture<Void> upsert(@NotNull JailInventoryEntity row) {
        return database.update(JailInventoryMapper.class, mapper -> mapper.upsert(row));
    }

    /**
     * What happens once a write is answered: it lands and leaves the map, whether still pending or
     * claimed meanwhile, or it is retried, or given up on as its stage says.
     */
    private void followWrite(@NotNull CompletableFuture<Void> written, @NotNull Unstored pending, int attemptsLeft) {
        JailInventoryEntity row = pending.row();
        written.thenRun(() -> landed(pending))
                .exceptionally(throwable -> {
                    retryLater(attemptsLeft, () -> retryWhilePending(pending, attemptsLeft - 1), () -> {
                        logFailure("store the belongings of " + row.playerUniqueIdentifier(), throwable);
                        giveUp(pending);
                    });
                    return null;
                });
    }

    /** A write that landed: its row leaves the map, whether still pending or answered for by a claim since. */
    private void landed(@NotNull Unstored pending) {
        UUID owner = pending.row().playerUniqueIdentifier();
        if (!leave(owner, pending.stage(), pending.row())) {
            leave(owner, Stage.CLAIMED, pending.row());
        }
    }

    /** A write that will not land: a file is handed back to its owner, a mark is dropped. */
    private void giveUp(@NotNull Unstored pending) {
        if (pending.stage() == Stage.MARK_PENDING) {
            dropFailedRelease(pending);
        } else {
            handBackUnstored(pending);
        }
    }

    /**
     * Writes the row again only while it is still the pending one. The check and the asking for the
     * write are one step on the map, so a claim cannot come between them: the writes go to the
     * database in the order they were asked for, so this one lands before the claim's delete. What
     * follows the write is attached after that step, because a write already answered runs it at
     * once, and it changes the map, which nothing may do from inside the step.
     */
    private void retryWhilePending(@NotNull Unstored pending, int attemptsLeft) {
        askIfPending(pending).ifPresent(written -> followWrite(written, pending, attemptsLeft));
    }

    /**
     * Asks for the write inside the map's step, so a claim cannot answer for the row between the check and the ask.
     * Only while the owner's entry is {@code pending} itself: a claim that did not take the row files the
     * same row again as an entry of its own, with a write of its own, and a retry that went on beside
     * that one would give up first and hand the belongings back while the other write lands.
     */
    private @NotNull Optional<CompletableFuture<Void>> askIfPending(@NotNull Unstored pending) {
        JailInventoryEntity row = pending.row();
        AtomicReference<CompletableFuture<Void>> asked = new AtomicReference<>();
        unstored.computeIfPresent(row.playerUniqueIdentifier(), (_, held) -> {
            if (held == pending) {
                asked.set(upsert(row));
            }
            return held;
        });
        return Optional.ofNullable(asked.get());
    }

    /**
     * A release's write that never landed leaves the row as it was, HELD. That is not lost: a login
     * of somebody who is not serving collects it. Dropped from the pending writes, so the shutdown
     * flush cannot file an AWAITING_RETURN row after the owner has collected.
     */
    private void dropFailedRelease(@NotNull Unstored pending) {
        leaveEntry(pending);
        StyledLog.entry("Jail", "Could not mark belongings as owed")
                .field("prisoner", pending.row().playerUniqueIdentifier())
                .field("outcome", "the row stays held; they collect it on their next login")
                .warn(logger);
    }

    /**
     * Puts belongings the database would not accept back on their owner.
     * <p>
     * A prisoner serving with their own things is wrong, and visible, and someone can fix it. A
     * prisoner whose things were emptied into a write that never landed has simply lost them.
     * Somebody offline cannot be handed anything, so their row stays pending for the shutdown flush.
     */
    private void handBackUnstored(@NotNull Unstored pending) {
        try {
            plugin.getServer().getScheduler().runTask(plugin, () -> handBackNow(pending));
        } catch (IllegalPluginAccessException stopping) {
            // The plugin is going down: the row stays pending for the shutdown flush.
        }
    }

    private void handBackNow(@NotNull Unstored pending) {
        JailInventoryEntity row = pending.row();
        Player owner = plugin.getServer().getPlayer(row.playerUniqueIdentifier());
        if (owner == null || !owner.isOnline()) {
            return;
        }
        if (!leaveEntry(pending)) {
            // A retry landed after all, a claim answers for it or filed it again as an entry of its
            // own, or a newer row replaced this one.
            return;
        }
        OptionalInt returned = restore(owner, row);
        if (returned.isEmpty()) {
            unstored.put(row.playerUniqueIdentifier(), new Unstored(Stage.FILE_PENDING, row)); // will not decode: kept for the shutdown flush
            return;
        }
        StyledLog.entry("Jail", "Could not store confiscated belongings, so they were handed straight back")
                .field("prisoner", owner.getName())
                .field("returned", returned.getAsInt())
                .field("outcome", "they serve with them; nothing was lost")
                .warn(logger);
    }

    /**
     * Takes the owner's entry out when it holds {@code row} itself in {@code stage}, whichever entry
     * that is, and answers whether it did. It asks about the row and not the entry because a write
     * that landed put that row in the database, whoever holds it now. A newer row, or the same row
     * in another stage, stays.
     */
    private boolean leave(@NotNull UUID owner, @NotNull Stage stage, @NotNull JailInventoryEntity row) {
        Unstored held = unstored.get(owner);
        return held != null && held.stage() == stage && held.row() == row && unstored.remove(owner, held);
    }

    /**
     * Takes {@code entry} out when it is still the owner's, and answers whether it did. The same row
     * filed again is another entry, and stays.
     */
    private boolean leaveEntry(@NotNull Unstored entry) {
        return unstored.remove(entry.row().playerUniqueIdentifier(), entry);
    }

    /**
     * Takes out the owner's entry if it is a file or a mark still pending, whatever its row. One a
     * claim answers for, or one in hand-over, stays.
     */
    private void leavePendingWrite(@NotNull UUID owner) {
        Unstored held = unstored.get(owner);
        if (held != null && (held.stage() == Stage.FILE_PENDING || held.stage() == Stage.MARK_PENDING)) {
            unstored.remove(owner, held);
        }
    }

    private void delete(@NotNull UUID playerUniqueIdentifier) {
        leavePendingWrite(playerUniqueIdentifier);
        database.update(JailInventoryMapper.class, mapper -> mapper.delete(playerUniqueIdentifier)).exceptionally(throwable -> {
            logFailure("clear the property room row of " + playerUniqueIdentifier, throwable);
            return null;
        });
    }

    /**
     * Runs {@code attempt} after a delay, or {@code giveUp} if there will be no attempt: none is
     * left once {@code attemptsLeft} is down to the one that just failed, and none is started while
     * the plugin is disabling.
     * <p>
     * Off the Bukkit scheduler: it is for getting back to the main thread, and the attempt only
     * hands a write to the database's own threads. It waits through {@link HomelandDatabase#after},
     * so a retry still waiting when the database closes is dropped, neither run nor given up on:
     * the shutdown flush stores a row still pending, and a claim left unanswered leaves its row in
     * place for the next login.
     */
    private void retryLater(int attemptsLeft, @NotNull Runnable attempt, @NotNull Runnable giveUp) {
        if (attemptsLeft <= 1 || !plugin.isEnabled()) {
            giveUp.run();
            return;
        }
        database.after(RETRY_DELAY).thenRun(attempt);
    }

    /**
     * Writes anything the vault took but could not store, on the way down.
     * <p>
     * Every stage is written, {@link Stage#CLAIMED} too. A claimed file is never in the database, since its own write has
     * not landed, so the claim answering for it finds nothing to delete and hands nothing over. Written here, the
     * belongings are kept. Left out, a claim the shutdown cut short would lose the only copy.
     * <p>
     * Waited for here, as the sentence flush is and for as long: no retry is started while the plugin is disabling,
     * a retry still waiting is dropped when the database closes, and the database is closed only
     * after this returns.
     * <p>
     * A claim the database is still answering can file its row back while a round writes, so what
     * is held is written again until nothing is, for at most {@link #SHUTDOWN_FLUSH_ROUNDS} rounds.
     */
    public void flushPendingWritesOnShutdown() {
        int stored = 0;
        for (int round = 0; round < SHUTDOWN_FLUSH_ROUNDS && !unstored.isEmpty(); round++) {
            List<JailInventoryEntity> rows = unstored.values().stream().map(Unstored::row).toList();
            try {
                database.awaitOnShutdown(database.batch(JailInventoryMapper.class, mapper -> rows.forEach(mapper::upsert)));
            } catch (RuntimeException exception) {
                StyledLog.entry("Jail", "Failed to flush unstored belongings on shutdown")
                        .field("sets", unstored.size())
                        .error(logger, exception);
                return;
            }
            rows.forEach(this::leaveWritten);
            stored += rows.size();
        }
        if (stored > 0) {
            StyledLog.entry("Jail", "Flushed unstored belongings on shutdown")
                    .field("sets", stored)
                    .info(logger);
        }
        if (!unstored.isEmpty()) {
            StyledLog.entry("Jail", "Belongings were still arriving when the shutdown flush ended, and were not stored")
                    .field("sets", unstored.size())
                    .field("owners", unstored.keySet())
                    .error(logger);
        }
    }

    /**
     * Takes out the entry that holds {@code row} itself, whatever its stage: the flush wrote that
     * row, and a claim answered meanwhile only changed the stage it is held in. A row that arrived
     * while the flush wrote is another row, and stays for the next round.
     */
    private void leaveWritten(@NotNull JailInventoryEntity row) {
        unstored.computeIfPresent(row.playerUniqueIdentifier(), (_, held) -> held.row() == row ? null : held);
    }

    /**
     * Whether jailing takes a prisoner's belongings at all. A config that has not loaded yet reads
     * as off: nothing is taken that the release path could not then be trusted to give back.
     */
    private boolean isEnabled() {
        return jailingConfig().map(JailingSettings::confiscateInventoryOnJail).orElse(false);
    }

    /** Whether a recaptured fugitive's haul is destroyed rather than dropped where they stood. */
    private boolean forfeitOnRecapture() {
        return jailingConfig().map(JailingSettings::forfeitBelongingsOnRecapture).orElse(true);
    }

    private @NotNull Optional<JailingSettings> jailingConfig() {
        try {
            return Optional.of(jailingConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }

    private void logFailure(@NotNull String action, @NotNull Throwable throwable) {
        StyledLog.entry("Jail", "Failed to " + action)
                .error(logger, throwable);
    }
}
