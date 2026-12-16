package com.minecraftcitiesnetwork.homelandsecurity.minigame.clue;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.ItemGives;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.util.BoundingBox;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.InvestigationLifecycleService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.SceneReachability;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueExtractEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueSearchStartEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.BrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.MurderClueCaptureMinigameSettings;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.AbstractObjectMinigame;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueItemMarks;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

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

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull MurderCrimeScene crimeScene;
    private final @NotNull MurderClueCaptureMinigameSettings config;
    private final @NotNull EventPublisher events;

    /** The clues this detective brushed out in an earlier search of the case, by id: found before this one began. */
    private final @NotNull Set<UUID> alreadyBrushedOut;

    /**
     * The clue items the world destroyed while this search ran, by the detective each named. Taken
     * back with what the search takes back if it is lost or called off, and never if it is won: the
     * case is then searched, and a take-back would only take points off it. Main thread only.
     */
    private final @NotNull CluesTakenBack lostWhileRunning;

    /**
     * Whether the reachability answer is still outstanding. Written on the main thread, read by the
     * timer's repaint, so it is volatile rather than synchronised.
     */
    private volatile boolean verifyingReachability;

    private final @NotNull Logger logger;

    public MurderClueCaptureMinigame(
            @NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper,
            @NotNull Supplier<PerformanceModeManager> performanceModeManager, @NotNull Supplier<SceneReachability> sceneReachability,
            @NotNull Supplier<HomelandDatabase> homelandDatabase, @NotNull Supplier<InvestigationManager> investigationManager,
            @NotNull Supplier<PacketBrushableManager> packetBrushableManager, @NotNull Supplier<DetectiveStepManager> detectiveStepManager,
            @NotNull Supplier<InvestigationLifecycleService> investigationLifecycleService, @NotNull Supplier<MinigameManager> minigameManager,
            @NotNull Supplier<CrimeSceneManager> crimeSceneManager,
            @NotNull Player player,
            @NotNull MurderInvestigation investigation,
            @NotNull MurderClueCaptureMinigameSettings config,
            @NotNull EventPublisher events,
            @NotNull Set<UUID> alreadyBrushedOut
    ) {
        super(plugin, investigationAccessHelper, performanceModeManager, sceneReachability, homelandDatabase, investigationManager, packetBrushableManager,
                detectiveStepManager, investigationLifecycleService, minigameManager, player, config.durationSeconds());
        this.logger = logger;
        this.investigation = Objects.requireNonNull(investigation, "investigation");
        this.crimeScene = investigation.crimeScene()
                .orElseGet(() -> (MurderCrimeScene) crimeSceneManager.get().activateScene(investigation));
        this.config = Objects.requireNonNull(config, "config");
        this.events = Objects.requireNonNull(events, "events");
        this.alreadyBrushedOut = Set.copyOf(alreadyBrushedOut);
        this.lostWhileRunning = new CluesTakenBack(investigation.uniqueIdentifier());

        // Track only ItemClues from the investigation (excludes corpse and other non-brushable clues)
        for (Clue<?> clue : investigation.clues()) {
            if (clue instanceof ItemClue) {
                trackEntity(clue);
                // Brushed out by this detective in an earlier search: found already. It is neither
                // placed again nor paid again, so a restart hands out no second item for it.
                if (alreadyBrushedOut.contains(clue.uniqueIdentifier())) {
                    markEntityCompleted(clue);
                }
            }
        }
    }

    @Override
    protected @NotNull UUID getEntityId(@NotNull Clue<?> clue) {
        return clue.uniqueIdentifier();
    }

    @Override
    protected @NotNull String actionbarFormat() {
        // The notice has to be the action bar itself, not a one-off send: the timer repaints the
        // action bar every second and would wipe anything written over it a moment later.
        if (verifyingReachability) {
            String verifying = config.actionbarVerifyingFormat();
            if (!verifying.isEmpty()) {
                return verifying;
            }
        }

        String format = config.clueActionbarFormat();
        return !format.isEmpty() ? format : config.actionbarFormat();
    }

    @Override
    protected @NotNull String actionbarPausedFormat() {
        return config.actionbarPausedFormat();
    }

    @Override
    protected boolean isShowActionbar() {
        return config.isShowActionbar();
    }

    @Override
    protected @NotNull String titleMiniMessage() {
        return config.titleMiniMessage();
    }

    @Override
    protected @NotNull String subtitleMiniMessage() {
        return config.subtitleMiniMessage();
    }

    @Override
    protected int titleFadeInTicks() {
        return config.titleFadeInTicks();
    }

    @Override
    protected int titleStayTicks() {
        return config.titleStayTicks();
    }

    @Override
    protected int titleFadeOutTicks() {
        return config.titleFadeOutTicks();
    }

    /**
     * Gets the murder investigation for this minigame.
     *
     * @return the investigation
     */
    public @NotNull MurderInvestigation investigation() {
        return investigation;
    }

    /**
     * The clue search running on a case, if there is one. A case has one search at a time: a second
     * detective starting another while the first ran left two searches over the same clues, and each
     * clue went to whichever search was asked first.
     */
    public static @NotNull Optional<MurderClueCaptureMinigame> activeFor(
            @NotNull MinigameManager minigames, @NotNull Investigation<?, ?> investigation) {
        UUID caseId = investigation.uniqueIdentifier();
        return minigames.allMinigames().stream()
                .filter(MurderClueCaptureMinigame.class::isInstance)
                .map(MurderClueCaptureMinigame.class::cast)
                .filter(minigame -> minigame.investigation().uniqueIdentifier().equals(caseId))
                .findFirst();
    }

    /**
     * Collects a clue: brushed out of the ground, or handed over because it could not be reached.
     * <p>
     * The clue's own line goes first and the search ends after it. Ended first, the last clue's
     * "Recovered" line came after the line that says every piece of evidence is secured, and its
     * announcement painted the search's clock back onto the action bar of a search that was over.
     *
     * @param clue the clue that was collected
     */
    public void collectClue(@NotNull Clue<?> clue) {
        if (isEntityCompleted(clue)) {
            return;
        }

        // Counted first, so the line and the announcement include this clue.
        markEntityCompleted(clue);
        boolean last = areAllEntitiesComplete();

        // Play sound
        SoundKeys.of(config.soundClueCollected()).ifPresent(sound -> player.playSound(Sound.sound(sound, Sound.Source.PLAYER, 1.0f, 1.0f)));

        // Show message with placeholders
        String clueName = PlainTextComponentSerializer.plainText().serialize(clue.keyedDescribable().name());
        Map<String, String> placeholders = actionBarPlaceholders();
        placeholders.put("%clue_name%", clueName);

        String message = config.messageClueCollected();
        if (!message.isEmpty()) {
            player.sendMessage(MiniMessageUtil.parseOrPlain(message, placeholders));
        }

        // The count on the action bar. Not for the last clue: the search ends now, and the end
        // clears the action bar.
        String announcementFormat = config.announcementClueCollected();
        if (!last && !announcementFormat.isEmpty()) {
            String announcement = announcementFormat
                    .replace("%clue_name%", clueName)
                    .replace("%collected%", String.valueOf(completedEntityCount()))
                    .replace("%total%", String.valueOf(trackedEntityCount()))
                    .replace("%remaining%", String.valueOf(remainingEntityCount()));

            int duration = config.announcementDurationTicks();
            showAnnouncement(announcement, duration > 0 ? duration : 40);
        }

        events.publish(new ClueExtractEvent(player, clue, investigation));

        completeWhenAllFound();
    }

    /**
     * A clue item the world destroyed while this search runs: burnt, despawned or fallen out of the
     * world. It is not taken back now. The search still counts the clue, since its block is already
     * brushed out and cannot be found a second time; taken back now, the detective's progress and the
     * search's count would disagree, and the search could be won short of the clue's share. So it is
     * taken back only if the search is lost or called off, with everything else the search takes back,
     * and the next search buries it again. A search that is won keeps it: the case is then searched,
     * and can never be searched again.
     *
     * @param detective the detective the item named, or who lost it
     * @param clueId    the clue
     */
    public void clueItemLost(@NotNull UUID detective, @NotNull UUID clueId) {
        lostWhileRunning.add(detective, clueId);
    }

    /**
     * Whether the search is being played: running, and not paused by staff. Only then may its clues
     * be brushed out, and only then is it won. Every brushing check and every win asks this.
     */
    public boolean isPlayable() {
        return state == MinigameState.RUNNING;
    }

    /**
     * The one place the search is won by its clues: every clue found, while it is played. A clue
     * that lands while it is paused - brushed out on the tick of the pause, or handed over by the
     * reachability check - is counted, and resuming asks again.
     */
    private void completeWhenAllFound() {
        if (areAllEntitiesComplete() && isPlayable()) {
            onComplete();
        }
    }

    /**
     * The one way a clue is completed, whoever calls: the inherited completion only counted it,
     * with no sound, line, extract event or award.
     */
    @Override
    public void onEntityComplete(@NotNull Clue<?> clue) {
        collectClue(clue);
    }

    @Override
    protected void onStart() {
        // Fire the clue search start event
        ClueSearchStartEvent startEvent = new ClueSearchStartEvent(player, investigation, this);
        events.publish(startEvent);

        if (startEvent.isCancelled()) {
            cancel();
            return;
        }

        // The corpse is a registered clue and divides the brushing award, but it is examined at the
        // body instead of being brushed out of the ground - counting it as brushed when the search
        // begins is what lets brushing the remaining clues add up to the configured total.
        // A clue brushed out in an earlier search counts as found and is not buried again. Paid to
        // this claim's session, which pays each clue once: a restart of the same claim pays nothing
        // more, and a new claim, whose progress starts again, is paid for what it carried over, so
        // the clues still add up to the configured total. All of them are saved in one write.
        List<Clue<?>> countedAtStart = Stream.<Clue<?>>concat(
                Stream.of(investigation.corpse()),
                trackedEntities().stream().filter(clue -> alreadyBrushedOut.contains(clue.uniqueIdentifier())))
                .toList();
        investigationAccessHelper.get().awardBrushClues(player, investigation, countedAtStart);

        // Activate brushables first (places suspicious sand), then send fake block packets
        crimeScene.activateBrushables();
        retireBrushedClues();
        crimeScene.sendBrushablePackets(player);

        // The search narrows the world to this case: every other scene's corpse hides for the
        // searcher until the run ends - cleanup() lifts it on every ending, admin cancel included.
        performanceModeManager.get().setCorpseFocus(player, investigation.uniqueIdentifier());

        // Show borders if configured
        if (config.isShowCrimeSceneBorders()) {
            crimeScene.showBorders(player);
        }

        // Play start sound
        SoundKeys.of(config.soundStart()).ifPresent(sound -> player.playSound(Sound.sound(sound, Sound.Source.PLAYER, 1.0f, 1.0f)));

        // Show start message
        sendConfigMessage(config.messageStart());

        // Last, so the clues are in their final blocks: activateBrushables relocates any spot the
        // world no longer allows, and verifying the old ones would judge blocks nothing is buried in.
        verifyClueReachability();

        // A restart with every clue already brushed out, and still held, has nothing left to look
        // for: it is won. Ended on the next tick, not here: the run is still starting.
        if (areAllEntitiesComplete() && plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (isActive()) {
                    sendConfigMessage(config.allFoundLine());
                    completeWhenAllFound();
                }
            });
        }
    }

    /** Takes back out of the world the clues this detective already brushed out of the ground. */
    private void retireBrushedClues() {
        for (BrushableAdapter adapter : List.copyOf(crimeScene.brushableAdapters())) {
            if (adapter instanceof PacketBrushableAdapter packetAdapter
                    && packetAdapter.clue().filter(this::isEntityCompleted).isPresent()) {
                removeBrushable(packetAdapter);
            }
        }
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

        for (BrushableAdapter adapter : crimeScene.brushableAdapters()) {
            if (!(adapter instanceof PacketBrushableAdapter packetAdapter)) {
                continue;
            }
            Optional<Clue<?>> adapterClue = packetAdapter.clue();
            if (adapterClue.isEmpty()) {
                continue;
            }

            // Only what this run is actually asking the detective to find. An adapter belonging to
            // some other case's scene, or a clue already collected, is none of this search's business.
            UUID clueId = adapterClue.get().uniqueIdentifier();
            if (!isTracking(clueId) || isEntityCompleted(adapterClue.get())) {
                continue;
            }

            adaptersByClue.put(clueId, packetAdapter);
            placements.put(clueId, packetAdapter.location());
        }

        // A clue the scene never buried is out of reach in the plainest way there is: it is nowhere
        // at all. The run tracks every ItemClue on the case, so it counts towards the total the
        // detective is asked to find, and no block in the world will ever yield it - the search
        // cannot be finished even in principle. That is the shape this whole check exists for, and
        // it takes no verifying to recognise, so these are owed to the detective whatever the
        // reachability answer turns out to be.
        Map<UUID, Clue<?>> trackedById = new LinkedHashMap<>();
        for (Clue<?> tracked : trackedEntities()) {
            trackedById.put(tracked.uniqueIdentifier(), tracked);
        }

        List<Clue<?>> unplacedClues = new ArrayList<>();
        for (UUID owed : UnreachableClues.unplaced(trackedById.keySet(), completedEntities, adaptersByClue.keySet())) {
            unplacedClues.add(trackedById.get(owed));
        }

        if (placements.isEmpty()) {
            // Nothing buried to check, but the scene may still owe clues it could not place. Handed
            // over on the next tick rather than here: this runs inside onStart, and the last clue
            // landing completes the run, which must not happen while the run is still starting.
            handOverLater(adaptersByClue, placements, unplacedClues, UnreachableClues::unreachableWithoutAnswer);
            return;
        }

        CompletableFuture<Set<Location>> answer;
        try {
            answer = sceneReachability.get()
                    .filterReachable(crimeScene.centerLocation(), List.copyOf(placements.values()));
        } catch (RuntimeException unavailable) {
            StyledLog.warn(logger, "Minigame", "Could not verify clue reachability for investigation " + investigation.uniqueIdentifier()
                            + ", the search starts with every buried clue in the world", unavailable);
            // Nothing was learnt about what was buried, so all of it stays where it is. What
            // was never buried is still owed regardless - no check was needed to know that.
            handOverLater(adaptersByClue, placements, unplacedClues, UnreachableClues::unreachableWithoutAnswer);
            return;
        }

        verifyingReachability = true;
        updateDisplay();

        int timeoutTicks = config.verificationTimeoutTicks();
        if (timeoutTicks <= 0) {
            timeoutTicks = DEFAULT_VERIFICATION_TIMEOUT_TICKS;
        }

        CompletableFuture<Set<Location>> limited = homelandDatabase.get().within(answer, Duration.ofMillis(timeoutTicks * 50L));
        UnreachableClues.grantsFrom(placements, limited, failure -> StyledLog.warnExpected(logger, "Minigame",
                        "Clue reachability check failed for investigation " + investigation.uniqueIdentifier()
                                + ", the search keeps every clue in the world", failure))
                .thenAccept(grants -> handOverLater(adaptersByClue, placements, unplacedClues, grants));
    }

    /**
     * Queues the handover for the main thread. The answer arrives off it, and blocks, displays and
     * inventories are only ever touched back on it. The ids to grant are asked for only there, after
     * the run is known to be still going.
     */
    private void handOverLater(
            @NotNull Map<UUID, PacketBrushableAdapter> adaptersByClue,
            @NotNull Map<UUID, Location> placements,
            @NotNull List<Clue<?>> unplacedClues,
            @NotNull Supplier<Set<UUID>> unreachable
    ) {
        if (placements.isEmpty() && unplacedClues.isEmpty()) {
            verifyingReachability = false;
            return;
        }
        if (!plugin.isEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin,
                () -> grantUnreachableClues(adaptersByClue, unreachable, unplacedClues));
    }

    /**
     * Hands over the clues no detective could have found, on the main thread.
     *
     * @param unreachable    the ids of the buried clues no detective can walk to, asked for once the run is known to be active
     * @param unplacedClues  the clues the scene never buried anywhere, owed regardless of the answer
     */
    private void grantUnreachableClues(
            @NotNull Map<UUID, PacketBrushableAdapter> adaptersByClue,
            @NotNull Supplier<Set<UUID>> unreachable,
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

        for (UUID clueId : unreachable.get()) {
            PacketBrushableAdapter adapter = adaptersByClue.get(clueId);
            if (adapter == null) {
                continue;
            }
            Optional<Clue<?>> adapterClue = adapter.clue();
            // Brushed while the check ran: the detective already has it, and the block is gone.
            // Or revealed and being collected: the reveal is at once, the collection is next tick.
            if (adapterClue.isEmpty() || isEntityCompleted(adapterClue.get()) || adapter.isRevealed()) {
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
            investigationAccessHelper.get().awardBrushClue(player, investigation, clue);

            // The one completion path a brushed clue takes, so the counter, the sound, the
            // announcement and the extract event are the same ones a real find produces.
            collectClue(clue);
        }

        investigationManager.get().saveInDatabase(investigation);
    }

    /**
     * Puts a granted clue in the detective's hands. Overflow lands at their feet rather than being
     * swallowed, because the brushing path it stands in for drops the item into the world too. It is
     * locked to the detective, since the clue was handed to them and nobody else earned it.
     */
    private void giveClueItem(@NotNull Clue<?> clue) {
        if (!(clue instanceof ItemClue itemClue)) {
            return;
        }

        ItemStack item = itemClue.item().clone();
        ClueItemMarks.stampBrushedBy(item, player.getUniqueId());
        ItemGives.giveOrDropOwned(player, item);
    }

    /**
     * Takes a granted clue's brushable back out of the world, so the scene is not left with a patch
     * of suspicious sand hiding evidence that is already in the detective's inventory.
     */
    private void removeBrushable(@NotNull PacketBrushableAdapter adapter) {
        // Revealed first, so the reveal pipeline stops treating the block as a clue.
        adapter.setRevealed(true);
        packetBrushableManager.get().removeAdapter(adapter);
    }

    @Override
    protected void onPause() {
        sendConfigMessage(config.messagePausedByStaff());
    }

    @Override
    protected void onResume() {
        sendConfigMessage(config.messageResumed());
        // Every clue may have come in while it was paused.
        completeWhenAllFound();
    }

    @Override
    public void onComplete() {
        super.onComplete();

        // Play completion sound
        SoundKeys.of(config.soundComplete()).ifPresent(sound -> player.playSound(Sound.sound(sound, Sound.Source.PLAYER, 1.0f, 1.2f)));

        // Show completion message
        sendConfigMessage(config.messageComplete());


        investigation.setStatus(InvestigationStatus.SEARCHED);

        // After the status, so the step system sees a case with no search left on it. Non-fatal on
        // purpose, exactly like the claim flow's own notification: a finished search must not fail
        // because a guidance system is not up yet.
        try {
            detectiveStepManager.get().notifySearchCompleted(player, investigation.uniqueIdentifier());
        } catch (IllegalStateException notReady) {
            // steps not initialized: the periodic refresh moves this detective on by itself
        }
    }

    @Override
    public void onTimeout() {
        super.onTimeout();

        // Play timeout sound
        SoundKeys.of(config.soundTimeout()).ifPresent(sound -> player.playSound(Sound.sound(sound, Sound.Source.PLAYER, 1.0f, 0.5f)));

        // Show timeout message
        sendConfigMessage(config.messageTimeout());

        // The clues taken back are no longer brushed, as for a cancel. Left brushed, a search begun
        // again would neither bury them nor hand them over. A take-back writes nothing for a case
        // whose progress is gone, so it holds whether or not the case goes cold below.
        unbrush(cleanRetrievedClues());

        crimeScene.deactivateBrushables();

        // A timed-out search is a failed case, not a step toward solving it: straight to COLD,
        // never through SEARCHED, so the step chain cannot read the failure as progress.
        // Only while the search still belongs to the case: a searcher dropped or released while
        // the clock ran has no claim left to fail, and whoever holds the case now must not watch
        // it go cold for a run that was never theirs.
        if (investigation.isDetective(player.getUniqueId()) && investigation.status() == InvestigationStatus.OPEN) {
            investigationLifecycleService.get().failSearch(investigation, "clue search timed out");
        }
    }

    /**
     * The clues whose items were taken back, or lost while the search ran, are no longer brushed: a
     * search begun again buries them. Each is taken from the detective its item named.
     */
    private void unbrush(@NotNull CluesTakenBack takenBack) {
        takenBack.byDetective().forEach((detective, clueIds) ->
                investigationAccessHelper.get().revokeBrushClues(detective, investigation, clueIds));
    }

    /**
     * Takes back the clues of this case that came out of the ground during a search that is lost or
     * called off: the ones the detective carries, and any lying on the ground.
     * <p>
     * A clue item carries the plugin's own mark and its case's id, so only this case's clues are
     * taken and nothing else is touched. One still lying where it popped out - an inventory that was
     * full, a detective who had not walked over it yet - used to be left there, a piece of evidence
     * for a search that never finished.
     *
     * @return what was taken back, with the clue items lost while the search ran
     */
    private @NotNull CluesTakenBack cleanRetrievedClues() {
        CluesTakenBack takenBack = lostWhileRunning;
        Arrays.stream(player.getInventory().getContents())
                .filter(Objects::nonNull)
                .filter(takenBack::addItem)
                .forEach(item -> player.getInventory().remove(item));
        // The scene's own world, near the scene: a detective who left by portal or warp is not in
        // it, and the world's every item is not this search's business.
        Location center = crimeScene.centerLocation();
        World sceneWorld = center.getWorld();
        if (sceneWorld == null) {
            return takenBack;
        }
        BoundingBox around = crimeScene.boundingBox().clone().expand(Math.max(0.0, config.clueSweepMarginBlocks()));
        for (Entity nearby : sceneWorld.getNearbyEntities(around, Item.class::isInstance)) {
            if (nearby instanceof Item dropped && takenBack.addItem(dropped.getItemStack())) {
                dropped.remove();
            }
        }
        return takenBack;
    }

    /**
     * A search staff end as won hands over what was still buried, and takes it out of the world.
     * <p>
     * Ended as won with nothing handed over, the case moved on to the analysis and the detective had
     * nothing to analyse: the scanner said they carried no evidence, and the search could not be
     * played again.
     * <p>
     * This deliberately does not go through {@link #collectClue}, as the handover of unreachable
     * clues does: a staff win earns the detective no brushing points ({@code awardBrushClue}), and
     * no {@link ClueExtractEvent} is fired, since nothing was extracted. A clue already revealed is
     * skipped: vanilla is dropping it and the collection lands next tick, so handing it over too
     * would give the detective two.
     */
    @Override
    public void forceWin() {
        if (!isActive()) {
            return;
        }
        Set<UUID> revealed = ForcedWinClues.revealedClueIds(crimeScene.brushableAdapters());
        ForcedWinClues.owed(trackedEntities(), this::isEntityCompleted, revealed).forEach(this::giveClueItem);
        crimeScene.deactivateBrushables();
        super.forceWin();
    }

    @Override
    public void onCancel() {
        // A canceled run must leave the world and the inventory as if it never started - but the
        // investigation status stays untouched, so the detective can play the search again. A clue
        // whose item it takes back is no longer brushed, so the next search buries it again; one
        // the detective put somewhere else stays brushed, and is not buried a second time.
        unbrush(cleanRetrievedClues());
        crimeScene.deactivateBrushables();
        crimeScene.hideBorders(player);
    }

    @Override
    protected void cleanup() {
        super.cleanup();
        crimeScene.hideBorders(player);
        performanceModeManager.get().clearCorpseFocus(player);
    }

    @Override
    protected @NotNull Map<String, String> actionBarPlaceholders() {
        Map<String, String> placeholders = super.actionBarPlaceholders();
        placeholders.put("%collected%", String.valueOf(completedEntityCount()));
        placeholders.put("%total%", String.valueOf(trackedEntityCount()));
        placeholders.put("%remaining%", String.valueOf(remainingEntityCount()));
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
    private void sendConfigMessage(@NotNull String message) {
        if (message.isEmpty()) return;

        player.sendMessage(MiniMessageUtil.parseOrPlain(message, actionBarPlaceholders()));
    }
}
