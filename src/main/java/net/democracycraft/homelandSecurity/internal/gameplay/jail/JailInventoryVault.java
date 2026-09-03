package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.data.config.game.JailingConfig;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailInventoryDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailInventoryDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailInventoryDaoRepository;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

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
    static final String STATUS_AWAITING_CONFISCATION = "AWAITING_CONFISCATION";

    /** Taken, and held for the length of the sentence. */
    static final String STATUS_HELD = "HELD";

    /** The sentence ended; the belongings are waiting to be handed back. */
    static final String STATUS_AWAITING_RETURN = "AWAITING_RETURN";

    /** Attempts at a single write or claim before the vault stops waiting for the database. */
    private static final int DATABASE_ATTEMPTS = 3;

    /** Ticks between those attempts. Long enough for a dropped connection to be replaced. */
    private static final long RETRY_DELAY_TICKS = 20L;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull JailInventoryDaoRepository repository;

    /**
     * Belongings taken off a prisoner that the database has not accepted yet, by prisoner.
     * <p>
     * The inventory is emptied the moment they are searched - waiting for the write would leave a
     * gap in which they could hand everything to somebody outside the gate - so until the row
     * lands, this map is the only copy that exists.
     */
    private final @NotNull Map<UUID, JailInventoryDaoImpl> pendingWrites = new ConcurrentHashMap<>();

    public JailInventoryVault(@NotNull HomelandSecurity plugin, @NotNull JailInventoryDaoRepository repository) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.repository = Objects.requireNonNull(repository, "repository");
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
                    if (existing.isPresent() || pendingWrites.containsKey(prisonerUniqueIdentifier)) {
                        StyledLog.entry("Jail", "Refused to confiscate onto belongings already held")
                                .field("prisoner", prisonerUniqueIdentifier)
                                .field("jailing", jailInstanceUniqueIdentifier)
                                .field("outcome", "they serve with what they are carrying; the held belongings are untouched")
                                .warn(plugin.getComponentLogger());
                        return;
                    }

                    Player prisoner = plugin.getServer().getPlayer(prisonerUniqueIdentifier);
                    if (prisoner == null || !prisoner.isOnline()) {
                        persist(JailInventoryDaoImpl.builder()
                                .jailChangeUuid(jailInstanceUniqueIdentifier)
                                .playerUniqueIdentifier(prisonerUniqueIdentifier)
                                .status(STATUS_AWAITING_CONFISCATION)
                                .build());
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
     * Main thread, and before they are moved, so a drop lands where the capture happened.
     *
     * @param prisoner the recaptured fugitive
     */
    public void seizeOnRecapture(@NotNull Player prisoner) {
        if (!isEnabled()) {
            return;
        }

        List<ItemStack> seized = emptyInventory(prisoner);
        if (seized.isEmpty()) {
            return;
        }

        if (!forfeitOnRecapture()) {
            for (ItemStack item : seized) {
                prisoner.getWorld().dropItemNaturally(prisoner.getLocation(), item);
            }
        }

        plugin.getJailNotificationService().notifyBelongingsForfeited(prisoner, seized.size());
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
                    if (STATUS_AWAITING_CONFISCATION.equals(row.get().getStatus())) {
                        // Freed before they ever logged in to be searched: nothing was taken, so
                        // there is nothing to owe them.
                        delete(prisonerUniqueIdentifier);
                        return;
                    }

                    JailInventoryDaoImpl owed = copyOf(row.get())
                            .setStatus(STATUS_AWAITING_RETURN)
                            .setReleasedAtEpochMs(System.currentTimeMillis());

                    Player owner = plugin.getServer().getPlayer(prisonerUniqueIdentifier);
                    if (owner == null || !owner.isOnline()) {
                        // Nothing is going to move, so nothing needs claiming. Marking the row owed
                        // is one write; claiming it would be a delete and a re-insert of the same
                        // blobs, to end where it started.
                        persist(owed);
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
    private void settleRowOnJoin(@NotNull Player player, @NotNull JailInventoryDao row) {
        boolean serving = plugin.getJailingManager()
                .getRemainingSentenceMs(player.getUniqueId())
                .orElse(0L) > 0L;

        if (STATUS_AWAITING_CONFISCATION.equals(row.getStatus())) {
            UUID currentJailing = plugin.getJailingManager()
                    .getActiveSentence(player.getUniqueId())
                    .map(JailHistoryDao::getChangeUuid)
                    .orElse(null);

            if (serving && isEnabled() && row.getJailChangeUuid().equals(currentJailing)) {
                take(row.getJailChangeUuid(), player);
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
            handBack(player, copyOf(row));
        }
    }

    /**
     * Empties a prisoner's inventory into the vault. Nothing on them means no row at all, so a
     * release later has nothing to look for.
     */
    private void take(@NotNull UUID jailInstanceUniqueIdentifier, @NotNull Player prisoner) {
        PlayerInventory inventory = prisoner.getInventory();
        ItemStack[] armor = dropJailProperty(inventory.getArmorContents());
        ItemStack offHand = JailProperty.isStamped(plugin, inventory.getItemInOffHand())
                ? ItemStack.empty()
                : inventory.getItemInOffHand();

        // The stack held on the cursor is in none of the arrays, and an arrest can land while a
        // screen is open - so it rides along on the end of the storage array, past the last real
        // slot. Nothing on return puts an item back in a slot that does not exist, so it is simply
        // placed wherever there is room.
        ItemStack[] storage = inventory.getStorageContents();
        ItemStack[] confiscated = dropJailProperty(Arrays.copyOf(storage, storage.length + 1));
        confiscated[storage.length] = JailProperty.isStamped(plugin, prisoner.getItemOnCursor())
                ? null
                : prisoner.getItemOnCursor();

        // The search happens either way, and before the decision about what is worth filing: a
        // prisoner carrying nothing but prison property has nothing to file and must still be
        // emptied.
        clearInventory(prisoner);

        int taken = countItems(confiscated) + countItems(armor) + (offHand.isEmpty() ? 0 : 1);
        if (taken == 0) {
            // Nothing of theirs. Any marker row left by an in-absentia sentencing has served its
            // purpose, and a release has nothing to look for.
            delete(prisoner.getUniqueId());
            return;
        }

        persist(JailInventoryDaoImpl.builder()
                .jailChangeUuid(jailInstanceUniqueIdentifier)
                .playerUniqueIdentifier(prisoner.getUniqueId())
                .status(STATUS_HELD)
                .storageBytes(ItemStack.serializeItemsAsBytes(confiscated))
                .armorBytes(ItemStack.serializeItemsAsBytes(armor))
                .offHandBytes(ItemStack.serializeItemsAsBytes(new ItemStack[]{offHand}))
                .confiscatedAtEpochMs(System.currentTimeMillis())
                .build());

        plugin.getJailNotificationService().notifyBelongingsConfiscated(prisoner, taken);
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
    private void handBack(@NotNull Player expectedOwner, @NotNull JailInventoryDaoImpl owed) {
        UUID ownerUniqueIdentifier = expectedOwner.getUniqueId();
        claim(ownerUniqueIdentifier, DATABASE_ATTEMPTS)
                .thenAccept(claimed -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    Player owner = plugin.getServer().getPlayer(ownerUniqueIdentifier);

                    if (claimed == Claim.ALREADY_GONE) {
                        return; // somebody else got there first; the belongings are already theirs
                    }
                    if (claimed == Claim.FAILED) {
                        // Nothing is lost - the row is still there and the next login retries -
                        // but an empty inventory and no explanation reads exactly like theft.
                        if (owner != null && owner.isOnline()) {
                            plugin.getJailNotificationService().notifyBelongingsHeld(owner);
                        }
                        return;
                    }

                    if (owner == null || !owner.isOnline()) {
                        persist(owed.setStatus(STATUS_AWAITING_RETURN)); // gone again: file it back
                        return;
                    }

                    plugin.getJailNotificationService().notifyBelongingsReturned(owner, restore(owner, owed));
                }));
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
    private int restore(@NotNull Player owner, @NotNull JailInventoryDao owed) {
        PlayerInventory inventory = owner.getInventory();
        int storageSize = inventory.getStorageContents().length;
        int armorSize = inventory.getArmorContents().length;

        // The same search a confiscation runs, and for the same reason: the stamp decides what
        // stays in the prison, so whatever comes off here unstamped is theirs and goes back on.
        List<ItemStack> theirsAlready = emptyInventory(owner);

        RestorePlan plan = planRestore(
                new StoredBelongings(
                        deserialize(owed.getStorageBytes()),
                        deserialize(owed.getArmorBytes()),
                        deserialize(owed.getOffHandBytes())),
                storageSize,
                armorSize);

        // Counted off the plan rather than the blobs: the same stacks, without deserializing all
        // three a second time to say how many there were.
        int returned = countItems(plan.storage()) + countItems(plan.armor())
                + (plan.offHand() == null || plan.offHand().isEmpty() ? 0 : 1)
                + plan.overflow().size();

        inventory.setStorageContents(plan.storage());
        inventory.setArmorContents(plan.armor());
        inventory.setItemInOffHand(plan.offHand());

        List<ItemStack> toFitIn = new ArrayList<>(plan.overflow());
        toFitIn.addAll(theirsAlready);

        for (ItemStack item : toFitIn) {
            for (ItemStack leftover : inventory.addItem(item).values()) {
                // Every slot is spoken for and there is still something left. Dropping it is the
                // only place left to put it, and losing it is not an option the vault has.
                owner.getWorld().dropItemNaturally(owner.getLocation(), leftover);
            }
        }

        return returned;
    }

    /** One prisoner's belongings, as the three arrays they were filed as. */
    record StoredBelongings(ItemStack[] storage, ItemStack[] armor, ItemStack[] offHand) {
    }

    /**
     * Where everything goes: the three arrays to write, and the items with no slot of their own,
     * which are fitted in wherever there is room.
     */
    record RestorePlan(ItemStack[] storage, ItemStack[] armor, @Nullable ItemStack offHand, @NotNull List<ItemStack> overflow) {
    }

    /**
     * Works out where every item goes before anything moves.
     * <p>
     * Everything that has a slot goes back to it. The stack a prisoner had on the cursor rides past
     * the last real slot when it is taken (see {@link #take}), and anything filed beyond the size of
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
                offHand.length > 0 ? offHand[0] : null,
                overflow);
    }

    /** Everything in an array from {@code from} onwards that is a real item. */
    private static void collectFrom(@NotNull List<ItemStack> destination, @Nullable ItemStack @NotNull [] items, int from) {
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
        PlayerInventory inventory = prisoner.getInventory();

        List<ItemStack> taken = new ArrayList<>();
        collectFrom(taken, dropJailProperty(inventory.getStorageContents()), 0);
        collectFrom(taken, dropJailProperty(inventory.getArmorContents()), 0);
        collectFrom(taken, dropJailProperty(new ItemStack[]{inventory.getItemInOffHand()}), 0);
        collectFrom(taken, dropJailProperty(new ItemStack[]{prisoner.getItemOnCursor()}), 0);

        clearInventory(prisoner);
        return taken;
    }

    private static void clearInventory(@NotNull Player prisoner) {
        PlayerInventory inventory = prisoner.getInventory();
        inventory.setStorageContents(new ItemStack[inventory.getStorageContents().length]);
        inventory.setArmorContents(new ItemStack[inventory.getArmorContents().length]);
        inventory.setItemInOffHand(null);
        prisoner.setItemOnCursor(null);
    }

    /**
     * A copy of an array with the prison's own property left out - it goes no further than the
     * gate.
     */
    private @NotNull ItemStack[] dropJailProperty(@Nullable ItemStack @NotNull [] items) {
        ItemStack[] kept = new ItemStack[items.length];
        for (int slot = 0; slot < items.length; slot++) {
            kept[slot] = JailProperty.isStamped(plugin, items[slot]) ? null : items[slot];
        }
        return kept;
    }

    private static @NotNull ItemStack[] deserialize(byte @Nullable [] bytes) {
        if (bytes == null || bytes.length == 0) {
            return new ItemStack[0];
        }
        return ItemStack.deserializeItemsFromBytes(bytes);
    }

    private static int countItems(@Nullable ItemStack @NotNull [] items) {
        int count = 0;
        for (ItemStack item : items) {
            if (item != null && !item.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    /**
     * A mutable copy of a row read back from the database, so the status and contents can be
     * rewritten through the same single save path.
     */
    private static @NotNull JailInventoryDaoImpl copyOf(@NotNull JailInventoryDao row) {
        return JailInventoryDaoImpl.builder()
                .jailChangeUuid(row.getJailChangeUuid())
                .playerUniqueIdentifier(row.getPlayerUniqueIdentifier())
                .status(row.getStatus())
                .storageBytes(row.getStorageBytes())
                .armorBytes(row.getArmorBytes())
                .offHandBytes(row.getOffHandBytes())
                .confiscatedAtEpochMs(row.getConfiscatedAtEpochMs())
                .releasedAtEpochMs(row.getReleasedAtEpochMs())
                .build();
    }

    /**
     * Reads the row and hands it to {@code body} on the main thread, because everything the vault
     * does with one touches an inventory. A read that fails is logged and nothing else happens: the
     * row is untouched, and the owner's next login tries again.
     */
    private @NotNull CompletableFuture<Void> withRowOnMainThread(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull String describeOwner,
            @NotNull Consumer<Optional<JailInventoryDao>> body
    ) {
        return repository.loadAsync(playerUniqueIdentifier)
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
     */
    private @NotNull CompletableFuture<Claim> claim(@NotNull UUID playerUniqueIdentifier, int attemptsLeft) {
        CompletableFuture<Claim> outcome = new CompletableFuture<>();
        repository.deleteByKeyAsync(playerUniqueIdentifier).whenComplete((removed, throwable) -> {
            if (throwable == null) {
                outcome.complete(Boolean.TRUE.equals(removed) ? Claim.TAKEN : Claim.ALREADY_GONE);
                return;
            }
            if (attemptsLeft > 1 && retryLater(() ->
                    claim(playerUniqueIdentifier, attemptsLeft - 1).thenAccept(outcome::complete))) {
                return;
            }
            logFailure("release the belongings of " + playerUniqueIdentifier, throwable);
            outcome.complete(Claim.FAILED);
        });
        return outcome;
    }

    private void persist(@NotNull JailInventoryDaoImpl row) {
        persist(row, DATABASE_ATTEMPTS);
    }

    /**
     * Stores a row, holding it in memory until the database accepts it.
     * <p>
     * A confiscation empties the prisoner before this runs, so a write that simply failed would
     * destroy what it was meant to protect. Retried, then given back, then written on the way down:
     * the belongings only stop existing if the server is killed outright.
     */
    private void persist(@NotNull JailInventoryDaoImpl row, int attemptsLeft) {
        pendingWrites.put(row.getPlayerUniqueIdentifier(), row);
        repository.saveAsync(row)
                .thenRun(() -> pendingWrites.remove(row.getPlayerUniqueIdentifier(), row))
                .exceptionally(throwable -> {
                    if (attemptsLeft > 1 && retryLater(() -> persist(row, attemptsLeft - 1))) {
                        return null;
                    }
                    logFailure("store the belongings of " + row.getPlayerUniqueIdentifier(), throwable);
                    handBackUnstored(row);
                    return null;
                });
    }

    /**
     * Puts belongings the database would not accept back on their owner.
     * <p>
     * A prisoner serving with their own things is wrong, and visible, and someone can fix it. A
     * prisoner whose things were emptied into a write that never landed has simply lost them.
     * Somebody offline cannot be handed anything, so their row stays pending for the shutdown flush.
     */
    private void handBackUnstored(@NotNull JailInventoryDaoImpl row) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player owner = plugin.getServer().getPlayer(row.getPlayerUniqueIdentifier());
            if (owner == null || !owner.isOnline()) {
                return;
            }
            if (!pendingWrites.remove(row.getPlayerUniqueIdentifier(), row)) {
                return; // a retry landed after all, or a newer row replaced this one
            }
            StyledLog.entry("Jail", "Could not store confiscated belongings, so they were handed straight back")
                    .field("prisoner", owner.getName())
                    .field("returned", restore(owner, row))
                    .field("outcome", "they serve with them; nothing was lost")
                    .warn(plugin.getComponentLogger());
        });
    }

    private void delete(@NotNull UUID playerUniqueIdentifier) {
        pendingWrites.remove(playerUniqueIdentifier);
        repository.deleteByKeyAsync(playerUniqueIdentifier).exceptionally(throwable -> {
            logFailure("clear the property room row of " + playerUniqueIdentifier, throwable);
            return null;
        });
    }

    /**
     * Schedules another attempt.
     *
     * @return false when the scheduler will not take it, which means the plugin is disabling - the
     *         shutdown flush is what covers that
     */
    private boolean retryLater(@NotNull Runnable attempt) {
        try {
            plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, attempt, RETRY_DELAY_TICKS);
            return true;
        } catch (RuntimeException schedulerUnavailable) {
            return false;
        }
    }

    /**
     * Writes anything the vault took but could not store, on the way down.
     * <p>
     * Straight down its own connection rather than through the repository: the async path
     * dispatches through the Bukkit scheduler, which refuses new tasks while the plugin is
     * disabling - the same reason the sentence flush does it this way.
     */
    public void flushPendingWritesOnShutdown() {
        if (pendingWrites.isEmpty()) {
            return;
        }

        String upsert = "INSERT INTO `jail_inventory` (`jail_change_uuid`, `player_unique_identifier`, `status`,"
                + " `storage_bytes`, `armor_bytes`, `off_hand_bytes`, `confiscated_at_epoch_ms`, `released_at_epoch_ms`)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                + " ON DUPLICATE KEY UPDATE `jail_change_uuid` = VALUES(`jail_change_uuid`),"
                + " `status` = VALUES(`status`), `storage_bytes` = VALUES(`storage_bytes`),"
                + " `armor_bytes` = VALUES(`armor_bytes`), `off_hand_bytes` = VALUES(`off_hand_bytes`),"
                + " `confiscated_at_epoch_ms` = VALUES(`confiscated_at_epoch_ms`),"
                + " `released_at_epoch_ms` = VALUES(`released_at_epoch_ms`)";

        int flushed = 0;
        try {
            flushed = plugin.getMySQLManager().executeWithConnection(connection -> {
                int written = 0;
                try (PreparedStatement statement = connection.prepareStatement(upsert)) {
                    for (JailInventoryDaoImpl row : pendingWrites.values()) {
                        statement.setString(1, row.getJailChangeUuid().toString());
                        statement.setString(2, row.getPlayerUniqueIdentifier().toString());
                        statement.setString(3, row.getStatus());
                        statement.setBytes(4, row.getStorageBytes());
                        statement.setBytes(5, row.getArmorBytes());
                        statement.setBytes(6, row.getOffHandBytes());
                        setNullableLong(statement, 7, row.getConfiscatedAtEpochMs());
                        setNullableLong(statement, 8, row.getReleasedAtEpochMs());
                        statement.addBatch();
                        written++;
                    }
                    statement.executeBatch();
                }
                return written;
            });
        } catch (RuntimeException exception) {
            StyledLog.entry("Jail", "Failed to flush unstored belongings on shutdown")
                    .field("sets", pendingWrites.size())
                    .error(plugin.getComponentLogger(), exception);
            return;
        }

        pendingWrites.clear();
        StyledLog.entry("Jail", "Flushed unstored belongings on shutdown")
                .field("sets", flushed)
                .info(plugin.getComponentLogger());
    }

    private static void setNullableLong(@NotNull PreparedStatement statement, int index, @Nullable Long value)
            throws java.sql.SQLException {
        if (value == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, value);
        }
    }

    /**
     * Whether jailing takes a prisoner's belongings at all. A config that has not loaded yet reads
     * as off: nothing is taken that the release path could not then be trusted to give back.
     */
    private boolean isEnabled() {
        JailingConfig config = jailingConfig();
        return config != null && config.isConfiscateInventoryOnJail();
    }

    /** Whether a recaptured fugitive's haul is destroyed rather than dropped where they stood. */
    private boolean forfeitOnRecapture() {
        JailingConfig config = jailingConfig();
        return config == null || config.isForfeitBelongingsOnRecapture();
    }

    private @Nullable JailingConfig jailingConfig() {
        try {
            return plugin.getJailingConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }

    private void logFailure(@NotNull String action, @NotNull Throwable throwable) {
        StyledLog.entry("Jail", "Failed to " + action)
                .error(plugin.getComponentLogger(), throwable);
    }
}
