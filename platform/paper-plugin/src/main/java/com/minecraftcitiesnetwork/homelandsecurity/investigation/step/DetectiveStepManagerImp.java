package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import java.util.function.BooleanSupplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.ProcessingGuideManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepChangedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStepProvider;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.LocationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.StepInfo;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Default {@link DetectiveStepManager}: one repeating task walks every tracked detective, keeps
 * their current step cached, and re-sends their action bar often enough to never flicker.
 * <p>
 * Two cadences run off one base task, both read from config on every pass so {@code /hs reload}
 * changes them without rescheduling (the bail system's hot-config precedent): the <em>bar</em>
 * cadence re-sends the action bar (default 20 ticks, the minigame's own rhythm), and the
 * <em>refresh</em> cadence recomputes which step each detective is on (default 40 ticks). Rendering
 * always reads the cached step, so a tick never waits on the progress ledger; the refresh updates
 * the cache asynchronously and fires {@link DetectiveStepChangedEvent} when the step moved.
 * <p>
 * A step that carries a location also drives a Directions guidance alongside the bar: pointed at
 * the step's target while the step is current, re-pointed when the step or its target changes,
 * stopped when the step has no location or tracking ends. The guidance is display only - every
 * step detects its own completion, never the guidance's arrival.
 */
public final class DetectiveStepManagerImp implements DetectiveStepManager {

    /** Base task period; both configured cadences are multiples counted from this. */
    private static final long BASE_PERIOD_TICKS = 5L;

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<InvestigationManager> investigationManager;
    private final @NotNull Supplier<MinigameManager> minigameManager;
    private final @NotNull Supplier<ProcessingGuideManager> processingGuideManager;
    private final @NotNull Supplier<PlayerTrackingManager> playerTrackingManager;
    private final @NotNull Supplier<DirectionService> directionService;
    private final @NotNull BooleanSupplier isInvestigationManagerReady;
    private final @NotNull Supplier<InvestigationProgressManager> investigationProgressManager;
    private final @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig;
    private final @NotNull List<InvestigationStepProvider<?>> providers = new CopyOnWriteArrayList<>();
    private final @NotNull Map<UUID, TrackedDetective> trackedDetectives = new ConcurrentHashMap<>();

    private @Nullable BukkitTask baseTask;
    private long barAccumulatorTicks;
    private long refreshAccumulatorTicks;

    /**
     * Everything the system remembers about one detective. Session-scoped on purpose: the defaults
     * are cheap to re-derive on the next login, so nothing here needs a table.
     */
    private static final class TrackedDetective {
        volatile boolean actionBarEnabled;
        volatile @Nullable UUID pinnedInvestigationId;
        volatile @Nullable UUID defaultInvestigationId;
        /**
         * The last scan found no live case, so the bar tick skips it. Cleared on every step refresh,
         * which covers what no event announces - cases still loading, a closed case reopened - and
         * when an assignment names them.
         */
        volatile boolean noLiveCase;
        volatile @Nullable CachedStep cachedStep;
        /** Whether the last thing on this player's action bar was ours, so we know to clear it. */
        volatile boolean actionBarShown;
        /** Where the Directions guidance this manager started points; null while none is active. */
        volatile @Nullable Location guidanceTarget;
        final @NotNull AtomicBoolean refreshing = new AtomicBoolean();
    }

    /**
     * The resolved current step of one investigation; no step means every step is complete.
     */
    record CachedStep(@NotNull UUID investigationId, @NotNull Optional<InvestigationStep<?>> step) {

        /** A case whose steps are all complete, or whose first step is not resolved yet. */
        CachedStep(@NotNull UUID investigationId) {
            this(investigationId, Optional.empty());
        }

        /** A case at this step. */
        CachedStep(@NotNull UUID investigationId, @NotNull InvestigationStep<?> step) {
            this(investigationId, Optional.of(step));
        }
    }

    public DetectiveStepManagerImp(@NotNull Plugin plugin, @NotNull Supplier<InvestigationManager> investigationManager,
            @NotNull Supplier<MinigameManager> minigameManager, @NotNull Supplier<ProcessingGuideManager> processingGuideManager,
            @NotNull Supplier<PlayerTrackingManager> playerTrackingManager, @NotNull Supplier<DirectionService> directionService,
            @NotNull BooleanSupplier isInvestigationManagerReady, @NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.investigationManager = investigationManager;
        this.minigameManager = minigameManager;
        this.processingGuideManager = processingGuideManager;
        this.playerTrackingManager = playerTrackingManager;
        this.directionService = directionService;
        this.isInvestigationManagerReady = isInvestigationManagerReady;
        this.investigationProgressManager = investigationProgressManager;
        this.investigationStepsConfig = investigationStepsConfig;
    }

    /**
     * Starts the tick task and picks up everyone already online - after a reload the join event
     * has long since fired for them.
     */
    public void start() {
        if (baseTask != null) {
            return;
        }

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            trackDetective(player);
        }

        baseTask = new BukkitRunnable() {
            @Override
            public void run() {
                tick();
            }
        }.runTaskTimer(plugin, BASE_PERIOD_TICKS, BASE_PERIOD_TICKS);
    }

    @Override
    public <InvestigationType extends Investigation<?, ?>> void registerProvider(@NotNull InvestigationStepProvider<InvestigationType> provider) {
        providers.add(Objects.requireNonNull(provider, "provider"));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The cast is unchecked but guarded by {@code isInstance}: a provider only ever receives
     * investigations its own class covers. Same idiom as
     * {@code CrimeSceneManagerImp#getScenesByType}.
     */
    @Override
    @SuppressWarnings("unchecked")
    public @NotNull <InvestigationType extends Investigation<?, ?>> List<InvestigationStep<InvestigationType>> getSteps(
            @NotNull InvestigationType investigation) {
        for (InvestigationStepProvider<?> provider : providers) {
            if (provider.investigationType().isInstance(investigation)) {
                InvestigationStepProvider<InvestigationType> typed = (InvestigationStepProvider<InvestigationType>) provider;
                return typed.getSteps(investigation);
            }
        }
        return List.of();
    }

    @Override
    public @NotNull <InvestigationType extends Investigation<?, ?>> CompletableFuture<Optional<InvestigationStep<InvestigationType>>> getCurrentStep(
            @NotNull Player detective,
            @NotNull InvestigationType investigation
    ) {
        List<InvestigationStep<InvestigationType>> steps = getSteps(investigation);

        // Sequentially composed: the current step is the first incomplete one, so later steps are
        // not even asked once it is found.
        CompletableFuture<Optional<InvestigationStep<InvestigationType>>> chain =
                CompletableFuture.completedFuture(Optional.empty());

        for (InvestigationStep<InvestigationType> step : steps) {
            chain = chain.thenCompose(found -> {
                if (found.isPresent()) {
                    return CompletableFuture.completedFuture(found);
                }
                return step.isCompleted(detective, investigation)
                        .exceptionally(_ -> false) // a failed check reads as not done, never as skipped
                        .thenApply(done -> done ? Optional.empty() : Optional.of(step));
            });
        }

        return chain;
    }

    @Override
    public void trackDetective(@NotNull Player player) {
        UUID playerId = player.getUniqueId();
        TrackedDetective state = trackedDetectives.computeIfAbsent(playerId, _ -> {
            TrackedDetective created = new TrackedDetective();
            created.actionBarEnabled = !isActionBarHiddenByDefault();
            return created;
        });

        resolveDefaultInvestigation(playerId, state);
    }

    @Override
    public void untrackDetective(@NotNull UUID playerUniqueIdentifier) {
        TrackedDetective state = trackedDetectives.remove(playerUniqueIdentifier);
        if (state == null) {
            return;
        }
        // Tracking ended, so the guidance that mirrored it ends with it. On a quit the player is
        // already unreachable, and Directions cleans up disconnects by itself.
        Player player = plugin.getServer().getPlayer(playerUniqueIdentifier);
        if (player != null) {
            stopGuidance(player, state);
        }
    }

    @Override
    public boolean isActionBarEnabled(@NotNull UUID playerUniqueIdentifier) {
        TrackedDetective state = trackedDetectives.get(playerUniqueIdentifier);
        return state != null && state.actionBarEnabled;
    }

    @Override
    public void setActionBarEnabled(@NotNull Player player, boolean enabled) {
        TrackedDetective state = trackedDetectives.computeIfAbsent(player.getUniqueId(), _ -> new TrackedDetective());
        state.actionBarEnabled = enabled;

        if (!enabled) {
            // Cleared right away instead of letting the last frame linger until it fades - the
            // minigame's cleanup does the same. Toggling the steps off silences both surfaces,
            // so the Directions guidance goes with the bar.
            player.sendActionBar(Component.empty());
            state.actionBarShown = false;
            stopGuidance(player, state);
        }
    }

    @Override
    public void pinInvestigation(@NotNull Player player, @NotNull UUID investigationUniqueIdentifier) {
        TrackedDetective state = trackedDetectives.computeIfAbsent(player.getUniqueId(), _ -> new TrackedDetective());
        state.pinnedInvestigationId = investigationUniqueIdentifier;

        investigationManager.get().getInvestigation(investigationUniqueIdentifier)
                .ifPresent(investigation -> refresh(player, investigation));
    }

    @Override
    public void notifyJoinedInvestigation(@NotNull UUID playerUniqueIdentifier, @NotNull UUID investigationUniqueIdentifier) {
        TrackedDetective state = trackedDetectives.computeIfAbsent(playerUniqueIdentifier, _ -> {
            TrackedDetective created = new TrackedDetective();
            created.actionBarEnabled = !isActionBarHiddenByDefault();
            return created;
        });
        state.defaultInvestigationId = investigationUniqueIdentifier;
    }

    @Override
    public @NotNull Optional<UUID> getFollowedInvestigation(@NotNull UUID playerUniqueIdentifier) {
        TrackedDetective state = trackedDetectives.get(playerUniqueIdentifier);
        if (state == null) {
            return Optional.empty();
        }
        return resolveFollowedInvestigation(playerUniqueIdentifier, state).map(Investigation::uniqueIdentifier);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Only the stored choice moves; the rule that reads it is untouched, so a detective who has
     * deliberately pinned some other case keeps it.
     */
    @Override
    public void notifySearchCompleted(@NotNull Player detective, @NotNull UUID searchedInvestigationUniqueIdentifier) {
        Objects.requireNonNull(searchedInvestigationUniqueIdentifier, "searchedInvestigationUniqueIdentifier");
        UUID playerId = detective.getUniqueId();

        TrackedDetective state = trackedDetectives.get(playerId);
        if (state == null) {
            return; // nothing follows anything for them; login resolution will pick a case up
        }

        // Resolved first, and it is what drops a dead pin - so a pin still standing below is live.
        Optional<UUID> followedId = resolveFollowedInvestigation(playerId, state).map(Investigation::uniqueIdentifier);

        var cases = investigationManager.get().getInvestigationsByDetectiveUniqueIdentifier(playerId);
        Optional<Investigation<?, ?>> found = followedId.isPresent()
                ? UnsearchedCaseSelection.nextCaseToSearch(cases, playerId, followedId.orElseThrow())
                : UnsearchedCaseSelection.nextCaseToSearch(cases, playerId);

        if (found.isEmpty() || followedId.equals(Optional.of(found.orElseThrow().uniqueIdentifier()))) {
            // Every case searched, or the steps already point at the one that is not: either way the
            // sequence carries on by itself on the next refresh.
            return;
        }
        Investigation<?, ?> next = found.orElseThrow();

        // The pin that named the case just searched has done its job - that search is over. Left
        // standing it outranks the switch and holds the steps on a scene with nothing left to do.
        // A pin on any other case is a choice the detective made and this does not overrule it.
        if (searchedInvestigationUniqueIdentifier.equals(state.pinnedInvestigationId)) {
            state.pinnedInvestigationId = null;
        } else if (state.pinnedInvestigationId != null) {
            return;
        }

        state.defaultInvestigationId = next.uniqueIdentifier();

        // Straight away rather than on the next refresh tick: the switch is the news, and a bar that
        // keeps naming the finished case for another second reads as the search not having counted.
        refresh(detective, next);
        Messages.send(detective, MessageKeys.STEPS_NEXT_UNSEARCHED, Messages.markup("title", next.title()));
    }

    @Override
    public @NotNull CompletableFuture<Void> refresh(@NotNull Player detective, @NotNull Investigation<?, ?> investigation) {
        TrackedDetective state = trackedDetectives.computeIfAbsent(detective.getUniqueId(), _ -> new TrackedDetective());

        // One refresh in flight per detective: a second request while one runs would race the cache
        // for no benefit - the running one is about to write the same answer.
        if (!state.refreshing.compareAndSet(false, true)) {
            return CompletableFuture.completedFuture(null);
        }

        return getCurrentStep(detective, investigation)
                .thenAccept(currentStep -> {
                    CachedStep previous = state.cachedStep;
                    CachedStep updated = new CachedStep(investigation.uniqueIdentifier(), currentStep.<InvestigationStep<?>>map(step -> step));
                    state.cachedStep = updated;

                    boolean changed = previous == null ? stepChanged(updated) : stepChanged(previous, updated);
                    if (changed && plugin.isEnabled()) {
                        CachedStep before = previous != null && previous.investigationId().equals(updated.investigationId())
                                ? previous : new CachedStep(updated.investigationId());
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            changeEvent(detective, investigation, before, updated).ifPresent(DetectiveStepChangedEvent::callEvent);
                            // The step just moved, so the guidance is re-pointed here instead of
                            // waiting for the next bar tick. Read back from the map: an untrack
                            // while the refresh was in flight must not resurrect a guidance.
                            TrackedDetective tracked = trackedDetectives.get(detective.getUniqueId());
                            if (tracked != null) {
                                syncGuidance(detective, tracked, investigation);
                            }
                        });
                    }
                })
                .whenComplete((_, _) -> state.refreshing.set(false));
    }

    /**
     * The event for a step that moved. {@code before} holds no step when the case had none yet, and
     * {@code updated} holds none when every step is done.
     */
    static @NotNull Optional<DetectiveStepChangedEvent> changeEvent(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull CachedStep before,
            @NotNull CachedStep updated) {
        Optional<InvestigationStep<?>> previousStep = before.step();
        Optional<InvestigationStep<?>> updatedStep = updated.step();
        // Both empty cannot be reached: stepChanged is false when no step is left on either side.
        return updatedStep
                .map(current -> previousStep
                        .map(earlier -> new DetectiveStepChangedEvent(detective, investigation, earlier, current))
                        .orElseGet(() -> DetectiveStepChangedEvent.started(detective, investigation, current)))
                .or(() -> previousStep.map(earlier -> DetectiveStepChangedEvent.finished(detective, investigation, earlier)));
    }

    /** First resolution of this investigation: only news if there is a step to announce. */
    private static boolean stepChanged(@NotNull CachedStep updated) {
        return updated.step().isPresent();
    }

    private static boolean stepChanged(@NotNull CachedStep previous, @NotNull CachedStep updated) {
        if (!previous.investigationId().equals(updated.investigationId())) {
            return stepChanged(updated);
        }
        Optional<String> previousKey = previous.step().map(InvestigationStep::stepKey);
        Optional<String> updatedKey = updated.step().map(InvestigationStep::stepKey);
        return !previousKey.equals(updatedKey);
    }

    private void tick() {
        Optional<InvestigationStepsConfig> loaded = stepsConfig();
        if (loaded.isEmpty()) {
            return; // configs still loading; nothing to render yet
        }
        InvestigationStepsConfig config = loaded.orElseThrow();

        barAccumulatorTicks += BASE_PERIOD_TICKS;
        refreshAccumulatorTicks += BASE_PERIOD_TICKS;

        boolean sendBar = barAccumulatorTicks >= config.actionBarIntervalTicks();
        boolean refreshDue = refreshAccumulatorTicks >= config.stepRefreshIntervalTicks();
        if (sendBar) {
            barAccumulatorTicks = 0;
        }
        if (refreshDue) {
            refreshAccumulatorTicks = 0;
        }
        if (!sendBar && !refreshDue) {
            return;
        }
        if (refreshDue) {
            for (TrackedDetective state : trackedDetectives.values()) {
                state.noLiveCase = false;
            }
        }

        for (Map.Entry<UUID, TrackedDetective> entry : trackedDetectives.entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player == null) {
                continue; // quit event will evict; skip until it does
            }

            TrackedDetective state = entry.getValue();
            Optional<Investigation<?, ?>> followed = resolveFollowedInvestigation(entry.getKey(), state);
            if (followed.isEmpty()) {
                stopGuidance(player, state); // nothing live to follow, so nowhere to guide to
                clearActionBar(player, state); // and no step to still be telling them to take
                continue; // not a detective of anything live: no bar, nothing to refresh
            }
            Investigation<?, ?> investigation = followed.orElseThrow();

            if (refreshDue || cacheMissesInvestigation(state, investigation)) {
                refresh(player, investigation);
            }

            if (sendBar) {
                // Same cadence as the bar, so a moving target (the nearest scanner) re-points
                // the guidance as the detective walks; an unchanged target is left alone.
                syncGuidance(player, state, investigation);
                if (state.actionBarEnabled && !actionBarOwnedElsewhere(player)) {
                    renderActionBar(player, state, investigation, config);
                }
            }
        }
    }

    /**
     * Whether something with a stronger claim currently owns this player's action bar: a running
     * minigame's countdown, the cuffs, the processing-room guide, or a track that is drawing.
     * <p>
     * Both re-send their line on their own cadence, so two writers make the bar flicker between
     * them. The step bar is the ambient one - always there, lowest urgency - so it is the one that
     * yields. Nothing to restore or notify: the next bar tick after the other owner ends starts
     * sending again on its own.
     */
    boolean actionBarOwnedElsewhere(@NotNull Player player) {
        if (minigameManager.get().getMinigameByPlayer(player).isPresent()) {
            return true;
        }
        if (HandCuffsImp.isCuffedNow(player.getUniqueId())) {
            return true; // the cuffs' own bar (officer + remaining time) outranks the ambient steps
        }
        try {
            if (processingGuideManager.get().isGuiding(player.getUniqueId())) {
                return true;
            }
            return playerTrackingManager.get().isDrawing(player.getUniqueId());
        } catch (IllegalStateException notReady) {
            return false; // guide managers still booting: nothing can be guiding yet
        }
    }

    /**
     * The investigation this detective's bar follows: the pin while it is live, else the most
     * recently joined, else whichever live investigation lists them - re-derived and cached so the
     * scan only happens when the cached choice went stale.
     */
    private @NotNull Optional<Investigation<?, ?>> resolveFollowedInvestigation(@NotNull UUID playerId, @NotNull TrackedDetective state) {
        Optional<Investigation<?, ?>> pinned = Optional.ofNullable(state.pinnedInvestigationId)
                .flatMap(pinnedId -> liveInvestigation(pinnedId, playerId));
        if (pinned.isPresent()) {
            return pinned;
        }
        state.pinnedInvestigationId = null; // a dead pin falls back for good

        Optional<Investigation<?, ?>> fallback = Optional.ofNullable(state.defaultInvestigationId)
                .flatMap(defaultId -> liveInvestigation(defaultId, playerId));
        if (fallback.isPresent()) {
            return fallback;
        }

        if (state.noLiveCase) {
            return Optional.empty();
        }

        // Scan as last resort, then cache the answer as the new default so the scan stays rare.
        for (Investigation<?, ?> candidate : investigationManager.get().getInvestigationsByDetectiveUniqueIdentifier(playerId)) {
            if (!candidate.status().isClosed()) {
                state.defaultInvestigationId = candidate.uniqueIdentifier();
                return Optional.of(candidate);
            }
        }

        state.defaultInvestigationId = null;
        state.noLiveCase = true;
        return Optional.empty();
    }

    private @NotNull Optional<Investigation<?, ?>> liveInvestigation(@NotNull UUID investigationId, @NotNull UUID playerId) {
        return investigationManager.get().getInvestigation(investigationId)
                .filter(investigation -> !investigation.status().isClosed() && investigation.isDetective(playerId));
    }

    private static boolean cacheMissesInvestigation(@NotNull TrackedDetective state, @NotNull Investigation<?, ?> investigation) {
        CachedStep cached = state.cachedStep;
        return cached == null || !cached.investigationId().equals(investigation.uniqueIdentifier());
    }

    private void renderActionBar(
            @NotNull Player player,
            @NotNull TrackedDetective state,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStepsConfig config
    ) {
        CachedStep cached = state.cachedStep;
        if (cached == null || !cached.investigationId().equals(investigation.uniqueIdentifier())) {
            return; // first refresh still in flight; the bar starts on the next pass
        }

        Optional<Component> bar;
        if (cached.step().isEmpty()) {
            bar = config.getAllStepsCompleteActionBar(Map.of("%investigation_title%",
                    PlainTextComponentSerializer.plainText().serialize(investigation.title())));
        } else {
            // The step's info is recomputed on every send - that is what keeps the distance live
            // and the nearest-scanner guidance switching as the detective walks.
            InvestigationStep<?> step = cached.step().orElseThrow();
            StepInfo info = resolveStepInfo(step, player, investigation);
            bar = config.getStepActionBar(step.stepKey(), info.placeholders());
        }

        bar.ifPresent(shown -> {
            player.sendActionBar(shown);
            state.actionBarShown = true;
        });
    }

    /**
     * Takes back the bar when the case being followed ends - solved, gone cold, or the detective
     * taken off it. Without this the last frame stands until the client fades it, still naming a
     * step on a case that is over.
     * <p>
     * Only ever clears a frame this manager put there. Every player who logs in is tracked, most
     * of them following nothing, so an unconditional clear here would wipe the bar of every
     * minigame, countdown and compass on the server once a second.
     */
    private void clearActionBar(@NotNull Player player, @NotNull TrackedDetective state) {
        if (!state.actionBarShown) {
            return;
        }
        state.actionBarShown = false;

        // Somebody else has taken the bar since: our frame is already painted over, and clearing
        // now would blank theirs instead.
        if (!actionBarOwnedElsewhere(player)) {
            player.sendActionBar(Component.empty());
        }
    }

    /**
     * Calls {@code getStepInfo} across the wildcard. Unchecked but safe: the step was produced by
     * the provider that matched this very investigation's class.
     */
    @SuppressWarnings("unchecked")
    private static @NotNull StepInfo resolveStepInfo(
            @NotNull InvestigationStep<?> step,
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation
    ) {
        return ((InvestigationStep<Investigation<?, ?>>) step).getStepInfo(detective, investigation);
    }

    /**
     * Points the Directions guidance at whatever the cached current step targets, or stops it
     * when there is nothing to point at: bar toggled off, a step without a location, or a cache
     * still resolving another investigation. Starting is skipped while the active guidance
     * already points at the same block - restarting on every pass would reset the Directions
     * boss bar for no visible change.
     * <p>
     * The distance action bar is untouched: the guidance is a second surface running alongside
     * it, never a replacement.
     */
    private void syncGuidance(@NotNull Player player, @NotNull TrackedDetective state, @NotNull Investigation<?, ?> investigation) {
        Optional<Location> wanted = Optional.empty();
        if (player.isOnline() && state.actionBarEnabled) {
            CachedStep cached = state.cachedStep;
            if (cached != null
                    && cached.investigationId().equals(investigation.uniqueIdentifier())
                    && cached.step().isPresent()
                    && cached.step().orElseThrow() instanceof LocationStep<?> locationStep) {
                wanted = resolveTargetLocation(locationStep, player, investigation);
            }
        }

        if (wanted.isEmpty()) {
            stopGuidance(player, state);
            return;
        }
        Location desired = wanted.orElseThrow();
        Location active = state.guidanceTarget;
        if (active != null && isSameTarget(active, desired)) {
            return; // already guiding there; leave the boss bar's progress alone
        }

        Optional<DirectionService> directions = directionService();
        if (directions.isEmpty()) {
            return;
        }
        directions.orElseThrow().startGuidance(player, desired); // replaces any previous guidance by itself
        state.guidanceTarget = desired.clone();
    }

    /**
     * Stops the guidance this manager started, if any. Steps detect their own arrival and
     * completion, so stopping here can never lose progress - the guidance is display only.
     */
    private void stopGuidance(@NotNull Player player, @NotNull TrackedDetective state) {
        Location target = state.guidanceTarget;
        if (target == null) {
            return; // this manager started none; another feature's guidance is not ours to stop
        }
        state.guidanceTarget = null;
        // Targeted: stops only while the live guidance still points at this step's location,
        // so a guidance another feature started over ours is left alone.
        directionService().ifPresent(directions -> directions.stopGuidanceTo(player, target));
    }

    /**
     * Whether the active guidance already points at the desired block. Compared per block: the
     * fixed targets (scene, scanner) never drift within one, and a new block is a real move.
     */
    private static boolean isSameTarget(@NotNull Location active, @NotNull Location desired) {
        return Objects.equals(active.getWorld(), desired.getWorld())
                && active.getBlockX() == desired.getBlockX()
                && active.getBlockY() == desired.getBlockY()
                && active.getBlockZ() == desired.getBlockZ();
    }

    /**
     * Calls {@code getTargetLocation} across the wildcard. Unchecked but safe for the same
     * reason as {@link #resolveStepInfo}: the step came from the provider matching this very
     * investigation's class.
     */
    @SuppressWarnings("unchecked")
    private static @NotNull Optional<Location> resolveTargetLocation(
            @NotNull LocationStep<?> step,
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation
    ) {
        return ((LocationStep<Investigation<?, ?>>) step).getTargetLocation(detective, investigation);
    }

    private @NotNull Optional<DirectionService> directionService() {
        try {
            return Optional.of(directionService.get());
        } catch (IllegalStateException notReadyYet) {
            return Optional.empty(); // service not constructed yet: nothing can be guiding either
        }
    }

    /**
     * Resolves which investigation the bar should default to: the one whose progress session
     * started most recently - "the one you joined last" derived from data that already exists,
     * instead of a new table.
     */
    private void resolveDefaultInvestigation(@NotNull UUID playerId, @NotNull TrackedDetective state) {
        if (!isInvestigationManagerReady.getAsBoolean()) {
            return;
        }

        investigationProgressManager.get().loadProgress(playerId)
                .thenAccept(sessions -> {
                    UUID latestInvestigationId = null;
                    long latestStartedAt = Long.MIN_VALUE;

                    for (var session : sessions) {
                        if (session.startedAt() <= latestStartedAt) {
                            continue;
                        }
                        Optional<Investigation<?, ?>> investigation = liveInvestigation(session.investigationId(), playerId);
                        if (investigation.isPresent()) {
                            latestInvestigationId = investigation.orElseThrow().uniqueIdentifier();
                            latestStartedAt = session.startedAt();
                        }
                    }

                    if (latestInvestigationId != null && state.defaultInvestigationId == null) {
                        state.defaultInvestigationId = latestInvestigationId;
                    }
                })
                .exceptionally(_ -> null); // no sessions, no default: the tick's scan covers it
    }

    private @NotNull Optional<InvestigationStepsConfig> stepsConfig() {
        try {
            return Optional.of(investigationStepsConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }

    private boolean isActionBarHiddenByDefault() {
        return stepsConfig().map(InvestigationStepsConfig::isActionBarHiddenByDefault).orElse(false);
    }

    /** A detective was given a case. */
    void detectiveAssigned(@NotNull UUID detective) {
        TrackedDetective state = trackedDetectives.get(detective);
        if (state != null) {
            state.noLiveCase = false; // the bar picks the case up on its next tick
        }
    }
}
