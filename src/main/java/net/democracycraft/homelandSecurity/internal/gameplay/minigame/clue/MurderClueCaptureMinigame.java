package net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueExtractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueSearchStartEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.data.config.minigame.MurderClueCaptureMinigameConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.AbstractObjectMinigame;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;

/**
 * Minigame where the detective must capture all clues from a murder investigation
 * within a configurable time limit.
 */
public final class MurderClueCaptureMinigame extends AbstractObjectMinigame<Clue<?>> {

    /**
     * Fallback wait for the reachability answer, in ticks, when the configured one is not positive.
     * The check reads blocks that are already loaded, so anything beyond a few seconds means it is
     * not coming - and waiting on it forever would leave the notice on screen for the whole search.
     */
    private static final int DEFAULT_VERIFICATION_TIMEOUT_TICKS = 60;

    private final MurderInvestigation investigation;
    private final MurderCrimeScene crimeScene;
    private final MurderClueCaptureMinigameConfig config;

    /**
     * Whether the reachability answer is still outstanding. Written on the main thread, read by the
     * timer's repaint, so it is volatile rather than synchronised.
     */
    private volatile boolean verifyingReachability;

    public MurderClueCaptureMinigame(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull MurderInvestigation investigation,
            @NotNull MurderClueCaptureMinigameConfig config
    ) {
        super(plugin, player, config.getDurationSeconds());
        this.investigation = Objects.requireNonNull(investigation, "investigation");
        this.crimeScene = investigation.getCrimeScene()
                .orElseGet(() -> (MurderCrimeScene) plugin.getCrimeSceneManager().activateScene(investigation));
        this.config = Objects.requireNonNull(config, "config");

        // Track only ItemClues from the investigation (excludes corpse and other non-brushable clues)
        for (Clue<?> clue : investigation.getClues()) {
            if (clue instanceof ItemClue) {
                trackEntity(clue);
            }
        }
    }

    @Override
    protected @NotNull UUID getEntityId(@NotNull Clue<?> clue) {
        return clue.getUniqueIdentifier();
    }

    @Override
    protected @NotNull String getActionbarFormat() {
        // The notice has to be the action bar itself, not a one-off send: the timer repaints the
        // action bar every second and would wipe anything written over it a moment later.
        if (verifyingReachability) {
            String verifying = config.getActionbarVerifyingFormat();
            if (verifying != null && !verifying.isEmpty()) {
                return verifying;
            }
        }

        String format = config.getClueActionbarFormat();
        return (format != null && !format.isEmpty()) ? format : config.getActionbarFormat();
    }

    @Override
    protected @NotNull String getActionbarPausedFormat() {
        return config.getActionbarPausedFormat();
    }

    @Override
    protected boolean isShowActionbar() {
        return config.isShowActionbar();
    }

    @Override
    protected @NotNull String getTitleMiniMessage() {
        return config.getTitleMiniMessage();
    }

    @Override
    protected @NotNull String getSubtitleMiniMessage() {
        return config.getSubtitleMiniMessage();
    }

    @Override
    protected int getTitleFadeInTicks() {
        return config.getTitleFadeInTicks();
    }

    @Override
    protected int getTitleStayTicks() {
        return config.getTitleStayTicks();
    }

    @Override
    protected int getTitleFadeOutTicks() {
        return config.getTitleFadeOutTicks();
    }

    /**
     * Gets the murder investigation for this minigame.
     *
     * @return the investigation
     */
    public @NotNull MurderInvestigation getInvestigation() {
        return investigation;
    }

    /**
     * Collects a clue (called when player extracts from brushable).
     *
     * @param clue the clue that was collected
     */
    public void collectClue(@NotNull Clue<?> clue) {
        if (isEntityCompleted(clue)) {
            return;
        }

        // Mark as complete first so counts are updated
        onEntityComplete(clue);

        // Play sound
        String soundClueCollected = config.getSoundClueCollected();
        if (soundClueCollected != null && !soundClueCollected.isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(soundClueCollected),
                    Sound.Source.PLAYER,
                    1.0f,
                    1.0f
            ));
        }

        // Show message with placeholders
        String clueName = PlainTextComponentSerializer.plainText().serialize(clue.getKeyedDescribable().getName());
        Map<String, String> placeholders = getActionBarPlaceholders();
        placeholders.put("%clue_name%", clueName);

        String message = config.getMessageClueCollected();
        if (message != null && !message.isEmpty()) {
            player.sendMessage(MiniMessageUtil.parseOrPlain(message, placeholders));
        }

        // Show announcement in ActionBar with collected count
        String announcementFormat = config.getAnnouncementClueCollected();
        if (announcementFormat != null && !announcementFormat.isEmpty()) {
            String announcement = announcementFormat
                    .replace("%clue_name%", clueName)
                    .replace("%collected%", String.valueOf(getCompletedEntityCount()))
                    .replace("%total%", String.valueOf(getTrackedEntityCount()))
                    .replace("%remaining%", String.valueOf(getRemainingEntityCount()));

            int duration = config.getAnnouncementDurationTicks();
            showAnnouncement(announcement, duration > 0 ? duration : 40);
        }

        // Fire clue extract event
        ClueExtractEvent extractEvent = new ClueExtractEvent(player, clue, investigation);
        extractEvent.callEvent();
    }

    @Override
    protected void onStart() {
        // Fire the clue search start event
        ClueSearchStartEvent startEvent = new ClueSearchStartEvent(player, investigation, this);
        startEvent.callEvent();

        if (startEvent.isCancelled()) {
            cancel();
            return;
        }

        // The corpse is a registered clue and divides the brushing award, but it is examined at the
        // body instead of being brushed out of the ground - counting it as brushed when the search
        // begins is what lets brushing the remaining clues add up to the configured total.
        plugin.getInvestigationAccessHelper().awardBrushClue(player, investigation, investigation.getCorpse());

        // Activate brushables first (places suspicious sand), then send fake block packets
        crimeScene.activateBrushables();
        crimeScene.sendBrushablePackets(player);

        // The search narrows the world to this case: every other scene's corpse hides for the
        // searcher until the run ends - cleanup() lifts it on every ending, admin cancel included.
        plugin.getPerformanceModeManager().setCorpseFocus(player, investigation.getUniqueIdentifier());

        // Show borders if configured
        if (config.isShowCrimeSceneBorders()) {
            crimeScene.showBorders(player);
        }

        // Play start sound
        String soundStart = config.getSoundStart();
        if (soundStart != null && !soundStart.isEmpty()) {

            player.playSound(Sound.sound(
                    Key.key(soundStart),
                    Sound.Source.PLAYER,
                    1.0f,
                    1.0f
            ));
        }

        // Show start message
        sendConfigMessage(config.getMessageStart());

        // Last, so the clues are in their final blocks: activateBrushables relocates any spot the
        // world no longer allows, and verifying the old ones would judge blocks nothing is buried in.
        verifyClueReachability();
    }

    /**
     * Checks that every clue this scene just buried can be walked to, and hands over the ones that
     * cannot.
     * <p>
     * The scene places clues on ground it believes is connected to the death spot, but the belief is
     * formed from block shapes alone. A clue behind a door that only opens one way, on a ledge a
     * player cannot climb, or in a pocket the flood fill thought it had entered, is a search that can
     * never be completed - and the detective has no way to tell that from being bad at looking.
     * <p>
     * Off the main thread and non-blocking: the search starts either way, and the answer catches up.
     * Every failure - no verifier, an exception, a slow answer - leaves the scene exactly as it was.
     */
    private void verifyClueReachability() {
        Map<UUID, PacketBrushableAdapter> adaptersByClue = new LinkedHashMap<>();
        Map<UUID, Location> placements = new LinkedHashMap<>();

        for (BrushableAdapter adapter : crimeScene.getBrushableAdapters()) {
            if (!(adapter instanceof PacketBrushableAdapter packetAdapter)) {
                continue;
            }
            Optional<Clue<?>> adapterClue = packetAdapter.getClue();
            if (adapterClue.isEmpty()) {
                continue;
            }

            // Only what this run is actually asking the detective to find. An adapter belonging to
            // some other case's scene, or a clue already collected, is none of this search's business.
            UUID clueId = adapterClue.get().getUniqueIdentifier();
            if (!isTracking(clueId) || isEntityCompleted(adapterClue.get())) {
                continue;
            }

            adaptersByClue.put(clueId, packetAdapter);
            placements.put(clueId, packetAdapter.getLocation());
        }

        // A clue the scene never buried is out of reach in the plainest way there is: it is nowhere
        // at all. The run tracks every ItemClue on the case, so it counts towards the total the
        // detective is asked to find, and no block in the world will ever yield it - the search
        // cannot be finished even in principle. That is the shape this whole check exists for, and
        // it takes no verifying to recognise, so these are owed to the detective whatever the
        // reachability answer turns out to be.
        Map<UUID, Clue<?>> trackedById = new LinkedHashMap<>();
        for (Clue<?> tracked : getTrackedEntities()) {
            trackedById.put(tracked.getUniqueIdentifier(), tracked);
        }

        List<Clue<?>> unplacedClues = new ArrayList<>();
        for (UUID owed : UnreachableClues.unplaced(trackedById.keySet(), completedEntities, adaptersByClue.keySet())) {
            unplacedClues.add(trackedById.get(owed));
        }

        if (placements.isEmpty()) {
            // Nothing buried to check, but the scene may still owe clues it could not place. Handed
            // over on the next tick rather than here: this runs inside onStart, and the last clue
            // landing completes the run, which must not happen while the run is still starting.
            handOverLater(adaptersByClue, placements, null, unplacedClues);
            return;
        }

        CompletableFuture<Set<Location>> answer;
        try {
            answer = plugin.getSceneReachability()
                    .filterReachable(crimeScene.getCenterLocation(), List.copyOf(placements.values()));
        } catch (RuntimeException unavailable) {
            StyledLog.warn(plugin.getComponentLogger(), "Minigame",
                    "Could not verify clue reachability for investigation " + investigation.getUniqueIdentifier()
                            + ", the search starts with every buried clue in the world: " + unavailable.getMessage());
            // Null: nothing was learnt about what was buried, so all of it stays where it is. What
            // was never buried is still owed regardless - no check was needed to know that.
            handOverLater(adaptersByClue, placements, null, unplacedClues);
            return;
        }

        verifyingReachability = true;
        updateDisplay();

        int timeoutTicks = config.getVerificationTimeoutTicks();
        if (timeoutTicks <= 0) {
            timeoutTicks = DEFAULT_VERIFICATION_TIMEOUT_TICKS;
        }

        plugin.getHomelandDatabase().within(answer, Duration.ofMillis(timeoutTicks * 50L))
                .handle((reachable, failure) -> {
                    if (failure != null) {
                        // Null, not an empty set: 'we did not find out' must never be read as
                        // 'nothing is reachable', which would empty the whole scene into a pocket.
                        // A wait the plugin's stop cut short is no failure of the check, and says nothing.
                        if (Failures.unwrap(failure) instanceof CancellationException) {
                            return null;
                        }
                        StyledLog.warn(plugin.getComponentLogger(), "Minigame",
                                "Clue reachability check failed for investigation "
                                        + investigation.getUniqueIdentifier()
                                        + ", the search keeps every clue in the world: " + describe(failure));
                        return null;
                    }
                    return reachable;
                })
                .thenAccept(reachable -> handOverLater(adaptersByClue, placements, reachable, unplacedClues));
    }

    /**
     * Queues the handover for the main thread. The answer arrives off it, and blocks, displays and
     * inventories are only ever touched back on it.
     */
    private void handOverLater(
            @NotNull Map<UUID, PacketBrushableAdapter> adaptersByClue,
            @NotNull Map<UUID, Location> placements,
            @Nullable Set<Location> reachable,
            @NotNull List<Clue<?>> unplacedClues
    ) {
        if (placements.isEmpty() && unplacedClues.isEmpty()) {
            verifyingReachability = false;
            return;
        }
        if (!plugin.isEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin,
                () -> grantUnreachableClues(adaptersByClue, placements, reachable, unplacedClues));
    }

    /**
     * Hands over the clues no detective could have found, on the main thread.
     *
     * @param reachable      the spots a detective can walk to, or {@code null} when nothing was learnt
     * @param unplacedClues  the clues the scene never buried anywhere, owed regardless of the answer
     */
    private void grantUnreachableClues(
            @NotNull Map<UUID, PacketBrushableAdapter> adaptersByClue,
            @NotNull Map<UUID, Location> placements,
            @Nullable Set<Location> reachable,
            @NotNull List<Clue<?>> unplacedClues
    ) {
        verifyingReachability = false;

        // The answer can land after the run has ended - a cancel, an admin force, a timeout of the
        // search itself, a detective who logged out. Nothing may be granted into a search nobody is
        // playing any more: the item would go into an inventory that is on its way to disk.
        if (!isActive() || !player.isOnline()) {
            return;
        }

        // Before any collecting: the last collected clue completes the run and clears the action bar,
        // and repainting it afterwards would leave a timer on screen for a search that is over.
        updateDisplay();

        List<Clue<?>> grants = new ArrayList<>();

        // The ones with nowhere to be first: there is no block to take back out of the world for
        // them, only the item to hand over.
        for (Clue<?> unplaced : unplacedClues) {
            if (isEntityCompleted(unplaced)) {
                continue;
            }
            grants.add(unplaced);
            giveClueItem(unplaced);
        }

        for (UUID clueId : UnreachableClues.unreachable(placements, reachable)) {
            PacketBrushableAdapter adapter = adaptersByClue.get(clueId);
            if (adapter == null) {
                continue;
            }
            Optional<Clue<?>> adapterClue = adapter.getClue();
            // Brushed while the check ran: the detective already has it, and the block is gone.
            if (adapterClue.isEmpty() || isEntityCompleted(adapterClue.get())) {
                continue;
            }

            grants.add(adapterClue.get());
            giveClueItem(adapterClue.get());
            removeBrushable(adapter);
        }

        if (grants.isEmpty()) {
            return;
        }

        // Ahead of the per-clue collection lines, so the reason is read before its consequences.
        Messages.send(player, MessageKeys.SEARCH_CLUES_UNREACHABLE_GRANTED,
                Messages.value("count", String.valueOf(grants.size())));

        for (Clue<?> clue : grants) {
            // A clue that could not be reached still counts as brushed for the case's progress:
            // failing to dig up evidence the scene buried out of reach is not the detective's doing.
            plugin.getInvestigationAccessHelper().awardBrushClue(player, investigation, clue);

            // The one completion path a brushed clue takes, so the counter, the sound, the
            // announcement and the extract event are the same ones a real find produces.
            collectClue(clue);
        }

        plugin.getInvestigationManager().saveInDatabase(investigation);
    }

    /**
     * A failed check, in words. Named rather than only messaged, because the one failure with no
     * message of its own is the timeout - the very case an operator needs to recognise in the log.
     */
    private static @NotNull String describe(@NotNull Throwable failure) {
        Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
        String message = cause.getMessage();
        return message != null ? message : cause.getClass().getSimpleName();
    }

    /**
     * Puts a granted clue in the detective's hands. Overflow lands at their feet rather than being
     * swallowed, because the brushing path it stands in for drops the item into the world too.
     */
    private void giveClueItem(@NotNull Clue<?> clue) {
        if (!(clue instanceof ItemClue itemClue)) {
            return;
        }

        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(itemClue.getItem().clone());
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    /**
     * Takes a granted clue's brushable back out of the world, so the scene is not left with a patch
     * of suspicious sand hiding evidence that is already in the detective's inventory.
     */
    private void removeBrushable(@NotNull PacketBrushableAdapter adapter) {
        // Revealed first, so the reveal pipeline stops treating the block as a clue.
        adapter.setRevealed(true);
        plugin.getPacketBrushableManager().removeAdapter(adapter);
    }

    @Override
    public void onComplete() {
        super.onComplete();

        // Play completion sound
        String soundComplete = config.getSoundComplete();
        if (soundComplete != null && !soundComplete.isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(soundComplete),
                    Sound.Source.PLAYER,
                    1.0f,
                    1.2f
            ));
        }

        // Show completion message
        sendConfigMessage(config.getMessageComplete());


        investigation.setStatus(InvestigationStatus.SEARCHED);

        // After the status, so the step system sees a case with no search left on it. Non-fatal on
        // purpose, exactly like the claim flow's own notification: a finished search must not fail
        // because a guidance system is not up yet.
        try {
            plugin.getDetectiveStepManager().notifySearchCompleted(player, investigation.getUniqueIdentifier());
        } catch (IllegalStateException notReady) {
            // steps not initialized: the periodic refresh moves this detective on by itself
        }
    }

    @Override
    public void onTimeout() {
        super.onTimeout();

        // Play timeout sound
        String soundTimeout = config.getSoundTimeout();
        if (soundTimeout != null && !soundTimeout.isEmpty()) {

            player.playSound(Sound.sound(
                    Key.key(soundTimeout),
                    Sound.Source.PLAYER,
                    1.0f,
                    0.5f
            ));
        }

        // Show timeout message
        sendConfigMessage(config.getMessageTimeout());

        cleanRetrievedClues();

        crimeScene.deactivateBrushables();

        // A timed-out search is a failed case, not a step toward solving it: straight to COLD,
        // never through SEARCHED, so the step chain cannot read the failure as progress.
        // Only while the search still belongs to the case: a searcher dropped or released while
        // the clock ran has no claim left to fail, and whoever holds the case now must not watch
        // it go cold for a run that was never theirs.
        if (investigation.isDetective(player.getUniqueId())) {
            plugin.getInvestigationLifecycleService().failSearch(investigation, "clue search timed out");
        }
    }

    /**
     * Cleans up any clues that were retrieved by the player during the minigame, removing them from the player's inventory.
     * This is called when the minigame times out to ensure that the player does not retain any clues when the game is canceled
     */
    private void cleanRetrievedClues() {
        Arrays.stream(player.getInventory().getContents())
                .filter(Objects::nonNull)
                .forEach(item -> {
                    var pdc = item.getPersistentDataContainer();

                    if(pdc.has(HomelandSecurityNamespacedKey.CLUE.getKey())){
                        var investigationUUIDString = pdc.get(HomelandSecurityNamespacedKey.INVESTIGATION.getKey(), PersistentDataType.STRING);

                        if(investigationUUIDString != null){

                            var investigationUUID = UUID.fromString(investigationUUIDString);

                            if(investigationUUID.equals(investigation.getUniqueIdentifier())){
                                player.getInventory().remove(item);
                            }

                        }
                    }
                });
    }

    @Override
    public void onCancel() {
        // A canceled run must leave the world and the inventory as if it never started - but the
        // investigation status stays untouched, so the detective can play the search again.
        cleanRetrievedClues();
        crimeScene.deactivateBrushables();
        crimeScene.hideBorders(player);
    }

    @Override
    protected void cleanup() {
        super.cleanup();
        crimeScene.hideBorders(player);
        plugin.getPerformanceModeManager().clearCorpseFocus(player);
    }

    @Override
    protected @NotNull Map<String, String> getActionBarPlaceholders() {
        Map<String, String> placeholders = super.getActionBarPlaceholders();
        placeholders.put("%collected%", String.valueOf(getCompletedEntityCount()));
        placeholders.put("%total%", String.valueOf(getTrackedEntityCount()));
        placeholders.put("%remaining%", String.valueOf(getRemainingEntityCount()));
        return placeholders;
    }

    /**
     * Sends one of the configured minigame lines to the player.
     * <p>
     * Through {@link MiniMessageUtil} rather than MiniMessage directly, for two reasons: the
     * template's {@code <prefix>} resolves, so a minigame line carries the same identity as every
     * other line the plugin sends, and the placeholder values are bound as literal text instead of
     * being substituted into the template and parsed as markup.
     */
    private void sendConfigMessage(@Nullable String message) {
        if (message == null || message.isEmpty()) return;

        player.sendMessage(MiniMessageUtil.parseOrPlain(message, getActionBarPlaceholders()));
    }
}
