package net.democracycraft.homelandSecurity.internal.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.step.DetectiveStepChangedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStepProvider;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.LocationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.StepInfo;
import net.democracycraft.homelandSecurity.api.service.DetectiveStepManager;
import net.democracycraft.homelandSecurity.api.service.DirectionService;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationStepsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseDetectiveAssignedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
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
public class DetectiveStepManagerImp implements DetectiveStepManager, Listener {

    /** Base task period; both configured cadences are multiples counted from this. */
    private static final long BASE_PERIOD_TICKS = 5L;

    private final @NotNull HomelandSecurity plugin;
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
        final AtomicBoolean refreshing = new AtomicBoolean();
    }

    /**
     * The resolved current step of one investigation; a null step means every step is complete.
     */
    private record CachedStep(@NotNull UUID investigationId, @Nullable InvestigationStep<?> step) {}

    public DetectiveStepManagerImp(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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
    public @NotNull <InvestigationType extends Investigation<?, ?>> List<InvestigationStep<InvestigationType>> getSteps(@NotNull InvestigationType investigation) {
        for (InvestigationStepProvider<?> provider : providers) {
            if (provider.getInvestigationType().isInstance(investigation)) {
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

        Investigation<?, ?> investigation = plugin.getInvestigationManager().getInvestigation(investigationUniqueIdentifier);
        if (investigation != null) {
            refresh(player, investigation);
        }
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
        return Optional.ofNullable(resolveFollowedInvestigation(playerUniqueIdentifier, state))
                .map(Investigation::getUniqueIdentifier);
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
        Investigation<?, ?> followed = resolveFollowedInvestigation(playerId, state);
        UUID followedId = followed != null ? followed.getUniqueIdentifier() : null;

        Investigation<?, ?> next = UnsearchedCaseSelection.nextCaseToSearch(
                plugin.getInvestigationManager().getInvestigationsByDetectiveUniqueIdentifier(playerId),
                playerId,
                followedId
        ).orElse(null);

        if (next == null || next.getUniqueIdentifier().equals(followedId)) {
            // Every case searched, or the steps already point at the one that is not: either way the
            // sequence carries on by itself on the next refresh.
            return;
        }

        // The pin that named the case just searched has done its job - that search is over. Left
        // standing it outranks the switch and holds the steps on a scene with nothing left to do.
        // A pin on any other case is a choice the detective made and this does not overrule it.
        if (searchedInvestigationUniqueIdentifier.equals(state.pinnedInvestigationId)) {
            state.pinnedInvestigationId = null;
        } else if (state.pinnedInvestigationId != null) {
            return;
        }

        state.defaultInvestigationId = next.getUniqueIdentifier();

        // Straight away rather than on the next refresh tick: the switch is the news, and a bar that
        // keeps naming the finished case for another second reads as the search not having counted.
        refresh(detective, next);
        Messages.send(detective, MessageKeys.STEPS_NEXT_UNSEARCHED, Messages.markup("title", next.getTitle()));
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
                    CachedStep updated = new CachedStep(investigation.getUniqueIdentifier(), currentStep.orElse(null));
                    state.cachedStep = updated;

                    if (stepChanged(previous, updated) && plugin.isEnabled()) {
                        InvestigationStep<?> previousStep = previous != null && previous.investigationId().equals(updated.investigationId())
                                ? previous.step() : null;
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            new DetectiveStepChangedEvent(detective, investigation, previousStep, updated.step()).callEvent();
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

    private static boolean stepChanged(@Nullable CachedStep previous, @NotNull CachedStep updated) {
        if (previous == null || !previous.investigationId().equals(updated.investigationId())) {
            // First resolution of this investigation: only news if there is a step to announce.
            return updated.step() != null;
        }
        String previousKey = previous.step() != null ? previous.step().getStepKey() : null;
        String updatedKey = updated.step() != null ? updated.step().getStepKey() : null;
        return !Objects.equals(previousKey, updatedKey);
    }

    private void tick() {
        InvestigationStepsConfig config = stepsConfig();
        if (config == null) {
            return; // configs still loading; nothing to render yet
        }

        barAccumulatorTicks += BASE_PERIOD_TICKS;
        refreshAccumulatorTicks += BASE_PERIOD_TICKS;

        boolean sendBar = barAccumulatorTicks >= config.getActionBarIntervalTicks();
        boolean refreshDue = refreshAccumulatorTicks >= config.getStepRefreshIntervalTicks();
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
            Investigation<?, ?> investigation = resolveFollowedInvestigation(entry.getKey(), state);
            if (investigation == null) {
                stopGuidance(player, state); // nothing live to follow, so nowhere to guide to
                clearActionBar(player, state); // and no step to still be telling them to take
                continue; // not a detective of anything live: no bar, nothing to refresh
            }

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
     * minigame's countdown, or the processing-room guide.
     * <p>
     * Both re-send their line on their own cadence, so two writers make the bar flicker between
     * them. The step bar is the ambient one - always there, lowest urgency - so it is the one that
     * yields. Nothing to restore or notify: the next bar tick after the other owner ends starts
     * sending again on its own.
     */
    private boolean actionBarOwnedElsewhere(@NotNull Player player) {
        if (plugin.getMinigameManager().getMinigameByPlayer(player) != null) {
            return true;
        }
        if (HandCuffsImp.isCuffedNow(player.getUniqueId())) {
            return true; // the cuffs' own bar (officer + remaining time) outranks the ambient steps
        }
        try {
            if (plugin.getProcessingGuideManager().isGuiding(player.getUniqueId())) {
                return true;
            }
            return plugin.getPlayerTrackingManager().isTracking(player.getUniqueId());
        } catch (IllegalStateException notReady) {
            return false; // guide managers still booting: nothing can be guiding yet
        }
    }

    /**
     * The investigation this detective's bar follows: the pin while it is live, else the most
     * recently joined, else whichever live investigation lists them - re-derived and cached so the
     * scan only happens when the cached choice went stale.
     */
    private @Nullable Investigation<?, ?> resolveFollowedInvestigation(@NotNull UUID playerId, @NotNull TrackedDetective state) {
        Investigation<?, ?> pinned = liveInvestigationOrNull(state.pinnedInvestigationId, playerId);
        if (pinned != null) {
            return pinned;
        }
        state.pinnedInvestigationId = null; // a dead pin falls back for good

        Investigation<?, ?> fallback = liveInvestigationOrNull(state.defaultInvestigationId, playerId);
        if (fallback != null) {
            return fallback;
        }

        if (state.noLiveCase) {
            return null;
        }

        // Scan as last resort, then cache the answer as the new default so the scan stays rare.
        for (Investigation<?, ?> candidate : plugin.getInvestigationManager().getInvestigationsByDetectiveUniqueIdentifier(playerId)) {
            if (!candidate.getStatus().isClosed()) {
                state.defaultInvestigationId = candidate.getUniqueIdentifier();
                return candidate;
            }
        }

        state.defaultInvestigationId = null;
        state.noLiveCase = true;
        return null;
    }

    private @Nullable Investigation<?, ?> liveInvestigationOrNull(@Nullable UUID investigationId, @NotNull UUID playerId) {
        if (investigationId == null) {
            return null;
        }
        Investigation<?, ?> investigation = plugin.getInvestigationManager().getInvestigation(investigationId);
        if (investigation == null || investigation.getStatus().isClosed() || !investigation.isDetective(playerId)) {
            return null;
        }
        return investigation;
    }

    private static boolean cacheMissesInvestigation(@NotNull TrackedDetective state, @NotNull Investigation<?, ?> investigation) {
        CachedStep cached = state.cachedStep;
        return cached == null || !cached.investigationId().equals(investigation.getUniqueIdentifier());
    }

    private void renderActionBar(
            @NotNull Player player,
            @NotNull TrackedDetective state,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStepsConfig config
    ) {
        CachedStep cached = state.cachedStep;
        if (cached == null || !cached.investigationId().equals(investigation.getUniqueIdentifier())) {
            return; // first refresh still in flight; the bar starts on the next pass
        }

        Component bar;
        if (cached.step() == null) {
            bar = config.getAllStepsCompleteActionBar(Map.of("%investigation_title%",
                    PlainTextComponentSerializer.plainText().serialize(investigation.getTitle())));
        } else {
            // The step's info is recomputed on every send - that is what keeps the distance live
            // and the nearest-scanner guidance switching as the detective walks.
            StepInfo info = resolveStepInfo(cached.step(), player, investigation);
            bar = config.getStepActionBar(cached.step().getStepKey(), info.placeholders());
        }

        if (bar != null) {
            player.sendActionBar(bar);
            state.actionBarShown = true;
        }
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
        Location desired = null;
        if (player.isOnline() && state.actionBarEnabled) {
            CachedStep cached = state.cachedStep;
            if (cached != null
                    && cached.investigationId().equals(investigation.getUniqueIdentifier())
                    && cached.step() instanceof LocationStep<?> locationStep) {
                desired = resolveTargetLocation(locationStep, player, investigation).orElse(null);
            }
        }

        if (desired == null) {
            stopGuidance(player, state);
            return;
        }
        if (isSameTarget(state.guidanceTarget, desired)) {
            return; // already guiding there; leave the boss bar's progress alone
        }

        DirectionService directions = directionService();
        if (directions == null) {
            return;
        }
        directions.startGuidance(player, desired); // replaces any previous guidance by itself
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
        DirectionService directions = directionService();
        if (directions != null) {
            // Targeted: stops only while the live guidance still points at this step's location,
            // so a guidance another feature started over ours is left alone.
            directions.stopGuidanceTo(player, target);
        }
    }

    /**
     * Whether the active guidance already points at the desired block. Compared per block: the
     * fixed targets (scene, scanner) never drift within one, and a new block is a real move.
     */
    private static boolean isSameTarget(@Nullable Location active, @NotNull Location desired) {
        return active != null
                && Objects.equals(active.getWorld(), desired.getWorld())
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

    private @Nullable DirectionService directionService() {
        try {
            return plugin.getDirectionService();
        } catch (IllegalStateException notReadyYet) {
            return null; // service not constructed yet: nothing can be guiding either
        }
    }

    /**
     * Resolves which investigation the bar should default to: the one whose progress session
     * started most recently - "the one you joined last" derived from data that already exists,
     * instead of a new table.
     */
    private void resolveDefaultInvestigation(@NotNull UUID playerId, @NotNull TrackedDetective state) {
        if (!plugin.isInvestigationManagerReady()) {
            return;
        }

        plugin.getInvestigationProgressManager().loadProgress(playerId)
                .thenAccept(sessions -> {
                    UUID latestInvestigationId = null;
                    long latestStartedAt = Long.MIN_VALUE;

                    for (var session : sessions) {
                        if (session.startedAt() <= latestStartedAt) {
                            continue;
                        }
                        Investigation<?, ?> investigation = liveInvestigationOrNull(session.investigationId(), playerId);
                        if (investigation != null) {
                            latestInvestigationId = investigation.getUniqueIdentifier();
                            latestStartedAt = session.startedAt();
                        }
                    }

                    if (latestInvestigationId != null && state.defaultInvestigationId == null) {
                        state.defaultInvestigationId = latestInvestigationId;
                    }
                })
                .exceptionally(_ -> null); // no sessions, no default: the tick's scan covers it
    }

    private @Nullable InvestigationStepsConfig stepsConfig() {
        try {
            return plugin.getInvestigationStepsConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }

    private boolean isActionBarHiddenByDefault() {
        InvestigationStepsConfig config = stepsConfig();
        return config != null && config.isActionBarHiddenByDefault();
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        trackDetective(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        untrackDetective(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDetectiveAssigned(@NotNull CaseDetectiveAssignedEvent event) {
        TrackedDetective state = trackedDetectives.get(event.getDetectiveUniqueIdentifier());
        if (state != null) {
            state.noLiveCase = false; // the bar picks the case up on its next tick
        }
    }
}
