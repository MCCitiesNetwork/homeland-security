package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.util.ClassHierarchy;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationCreateEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.Perpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.DetectiveInactivityEvaluator;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationPersistenceService;

public class InvestigationManagerImp implements InvestigationManager {

    private final @Nullable InvestigationPersistenceService<MurderInvestigationDto> persistence;

    private final @NotNull DetectiveInvestigationIndex byDetective = new DetectiveInvestigationIndex();

    private final @NotNull Map<UUID, Investigation<?, ?>> byId = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, Set<Investigation<?, ?>>> byVictim = new ConcurrentHashMap<>();

    /** Cases deleted this session; their saves are refused so no async chain can resurrect them. */
    private final @NotNull Set<UUID> deletedInvestigationIds = ConcurrentHashMap.newKeySet();
    private final @NotNull Map<UUID, Set<Investigation<?, ?>>> byPerpetrator = new ConcurrentHashMap<>();
    private final @NotNull InvestigationHost plugin;
    /**
     * Type index keyed by any Investigation type (concrete class, superclass or interface).
     * <p>
     * When an investigation is added, it gets registered under all related types in its hierarchy.
     */
    private final @NotNull Map<Class<? extends Investigation<?, ?>>, Set<Investigation<?, ?>>> byType = new ConcurrentHashMap<>();

    /**
     * Takes cases away from detectives who sat on them. Driven by the lookups below instead of a
     * scheduled task, and internally throttled, so ordinary reads stay cheap.
     */
    private final @NotNull DetectiveInactivityEvaluator inactivityEvaluator;

    /**
     * Creates an InvestigationManager without persistence support.
     */
    public InvestigationManagerImp(@NotNull InvestigationHost plugin) {
        this.persistence = null;
        this.plugin = plugin;
        // Reads the index directly: going through investigations() would re-enter the evaluator.
        this.inactivityEvaluator = new DetectiveInactivityEvaluator(plugin.plugin(), plugin.plugin().getLogger(), plugin::investigationProgressManager,
                plugin::investigationLifecycleService, plugin::investigationProgressConfig, plugin::detectiveNotificationConfig,
                () -> List.copyOf(byId.values()));
    }

    /**
     * Creates an InvestigationManager with persistence support.
     *
     * @param persistence the persistence service
     */
    public InvestigationManagerImp(@NotNull InvestigationPersistenceService<MurderInvestigationDto> persistence, @NotNull InvestigationHost plugin) {
        this.persistence = persistence;
        this.plugin = plugin;
        // Reads the index directly: going through investigations() would re-enter the evaluator.
        this.inactivityEvaluator = new DetectiveInactivityEvaluator(plugin.plugin(), plugin.plugin().getLogger(), plugin::investigationProgressManager,
                plugin::investigationLifecycleService, plugin::investigationProgressConfig, plugin::detectiveNotificationConfig,
                () -> List.copyOf(byId.values()));
    }

    /**
     * @return the inactivity evaluator driven by this manager's lookups.
     */
    public @NotNull DetectiveInactivityEvaluator inactivityEvaluator() {
        return inactivityEvaluator;
    }

    @NotNull
    @Override
    public Collection<Investigation<?, ?>> investigations() {
        inactivityEvaluator.maybeEvaluate();
        return List.copyOf(byId.values());
    }

    /**
     * Every case held now, as a live view rather than {@link #investigations()}'s copy, for a count
     * or a sort that walks them once on the main thread, such as Home's case board label on every
     * render. It changes as cases come and go. It runs the inactivity sweep first when one is due, as
     * every other lookup does, since the sweep has no timer of its own.
     */
    public @NotNull Collection<Investigation<?, ?>> investigationsView() {
        inactivityEvaluator.maybeEvaluate();
        return Collections.unmodifiableCollection(byId.values());
    }

    @NotNull
    @Override
    @SuppressWarnings("unchecked")
    public <InvestigationType extends Investigation<?, ?>> Collection<InvestigationType> getInvestigationsByType(
            @NotNull Class<InvestigationType> investigationTypeClass) {
        Objects.requireNonNull(investigationTypeClass, "investigationTypeClass");
        inactivityEvaluator.maybeEvaluate();
        Set<Investigation<?, ?>> set = byType.get(investigationTypeClass);
        if (set == null || set.isEmpty()) return Collections.emptyList();

        return set.stream()
                .filter(investigationTypeClass::isInstance)
                .map(investigation -> (InvestigationType) investigation)
                .toList();
    }

    @Override
    public @NotNull CompletableFuture<Void> saveInDatabase(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");

        // A deleted case never saves again: see removeInvestigation's tombstone.
        if (deletedInvestigationIds.contains(investigation.uniqueIdentifier())) {
            return CompletableFuture.completedFuture(null);
        }

        InvestigationPersistenceService<MurderInvestigationDto> investigationPersistenceService = this.persistence;
        if (investigationPersistenceService == null) {
            StyledLog.warn(plugin.plugin().getLogger(), "Investigations", "Cannot save investigation - persistence service is null");
            return CompletableFuture.completedFuture(null);
        }
        if (!plugin.plugin().isEnabled()) {
            return CompletableFuture.completedFuture(null);
        }

        try {
            if (investigation instanceof MurderInvestigation murder) {
                // Not logged: every progress award, status change and detective assignment saves.
                return investigationPersistenceService.saveAsync(murder.toDto())
                        .exceptionally(ex -> {
                            StyledLog.error(plugin.plugin().getLogger(), "Investigations", "Failed to persist investigation "
                                    + investigation.uniqueIdentifier() + ": " + ex);
                            return null;
                        });
            }
        } catch (Throwable t) {
            StyledLog.error(plugin.plugin().getLogger(), "Investigations", "Persistence threw for investigation "
                    + investigation.uniqueIdentifier() + ": " + t);
        }

        return CompletableFuture.completedFuture(null);
    }

    /**
     * Adds an investigation to in-memory indexes.
     *
     * @param persist if true, the investigation will be persisted asynchronously.
     */

    @Override
    public synchronized void addInvestigation(@NotNull Investigation<?, ?> investigation, boolean persist) {
        Objects.requireNonNull(investigation, "investigation");
        UUID id = Objects.requireNonNull(investigation.uniqueIdentifier(), "investigation.uniqueIdentifier()");

        Investigation<?, ?> previous = byId.put(id, investigation);
        if (previous != null) {
            removeFromIndexes(previous);
        }

        // Victim index
        investigation.victim();
        UUID victimId = investigation.victim().uniqueIdentifier();
        byVictim.computeIfAbsent(victimId, _ -> ConcurrentHashMap.newKeySet()).add(investigation);

        // Perpetrator index
        for (Object perpetratorObj : investigation.perpetrators()) {
            if (!(perpetratorObj instanceof Perpetrator perpetrator)) continue;
            UUID perpId = perpetrator.uniqueIdentifier();
            byPerpetrator.computeIfAbsent(perpId, _ -> ConcurrentHashMap.newKeySet()).add(investigation);
        }

        // Type index: register under the whole hierarchy (class/superclasses/interfaces)
        for (Class<? extends Investigation<?, ?>> type : ClassHierarchy.<Investigation<?, ?>>within(Investigation.class, investigation.getClass())) {
            byType.computeIfAbsent(type, _ -> ConcurrentHashMap.newKeySet()).add(investigation);
        }

        byDetective.add(investigation);

        // Set mutation callback to auto-save on changes
        if (investigation instanceof InvestigationImp<?,?> investigationImp) {
            investigationImp.setOnMutateCallback(() -> {
                saveInDatabase(investigation);
            });
        }

        // Persist asynchronously (never block the server thread).
        if (persist) {
            saveInDatabase(investigation);
            // Fire event only for new investigations (not when loading from database)
            Bukkit.getPluginManager().callEvent(new InvestigationCreateEvent(investigation));
        }
    }

    @Override
    public synchronized void removeInvestigation(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        UUID id = investigation.uniqueIdentifier();

        // Tombstoned first, unconditionally: removal means deletion, and any save of this case
        // that fires from here on - a straggling onMutate, an autosave - must become a no-op.
        // Without this, an async save chain racing the row deletion re-inserts the base row and
        // either resurrects the case as a childless zombie or dies on child foreign keys.
        deletedInvestigationIds.add(id);

        unloadInvestigation(investigation);
    }

    /**
     * Takes a case out of play without deleting it: gone from every lookup and from the inactivity
     * evaluator, but not tombstoned. A voided case is unloaded, not removed, because the tombstone
     * would refuse every save of it after a reinstate brought it back.
     */
    public void unloadInvestigation(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        UUID id = investigation.uniqueIdentifier();

        Investigation<?, ?> current = byId.remove(id);
        if (current == null) return;

        removeFromIndexes(current);
        inactivityEvaluator.forget(id);
    }

    /**
     * @return whether this manager holds exactly this instance of the case. False once the case is
     *         unloaded or removed, and false for another instance with the same id, such as a copy
     *         built for review or one replaced by a reinstate.
     */
    public boolean isLive(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        return byId.get(investigation.uniqueIdentifier()) == investigation;
    }

    /**
     * Whether the case was deleted this session, so that no save of it will be written. Package
     * private: only the test that tells an unloaded case from a removed one reads it.
     */
    boolean isDeleted(@NotNull UUID caseId) {
        return deletedInvestigationIds.contains(Objects.requireNonNull(caseId, "caseId"));
    }

    private void removeFromIndexes(@NotNull Investigation<?, ?> investigation) {
        byDetective.remove(investigation);

        // Victim
        investigation.victim();
        UUID victimId = investigation.victim().uniqueIdentifier();
        {
            Set<Investigation<?, ?>> set = byVictim.get(victimId);
            if (set != null) {
                set.remove(investigation);
                if (set.isEmpty()) byVictim.remove(victimId);
            }
        }

        // Perpetrators
        for (Object perpetratorObj : investigation.perpetrators()) {
            if (!(perpetratorObj instanceof Perpetrator perpetrator)) continue;
            UUID perpId = perpetrator.uniqueIdentifier();
            Set<Investigation<?, ?>> set = byPerpetrator.get(perpId);
            if (set != null) {
                set.remove(investigation);
                if (set.isEmpty()) byPerpetrator.remove(perpId);
            }
        }

        // Types
        for (Class<? extends Investigation<?, ?>> type : ClassHierarchy.<Investigation<?, ?>>within(Investigation.class, investigation.getClass())) {
            Set<Investigation<?, ?>> set = byType.get(type);
            if (set != null) {
                set.remove(investigation);
                if (set.isEmpty()) byType.remove(type);
            }
        }
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> getInvestigationsByPerpetratorUniqueIdentifier(@NotNull UUID perpetratorUniqueIdentifier) {
        Objects.requireNonNull(perpetratorUniqueIdentifier, "perpetratorUniqueIdentifier");
        Set<Investigation<?, ?>> set = byPerpetrator.get(perpetratorUniqueIdentifier);
        if (set == null || set.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableCollection(new ArrayList<>(set));
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> getInvestigationsByVictimUniqueIdentifier(@NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        Set<Investigation<?, ?>> set = byVictim.get(victimUniqueIdentifier);
        if (set == null || set.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableCollection(new ArrayList<>(set));
    }

    @Override
    public boolean victimHasInvestigations(@NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        Set<Investigation<?, ?>> set = byVictim.get(victimUniqueIdentifier);
        return set != null && !set.isEmpty();
    }

    @Override
    public boolean perpetratorHasInvestigations(@NotNull UUID perpetratorUniqueIdentifier) {
        Objects.requireNonNull(perpetratorUniqueIdentifier, "perpetratorUniqueIdentifier");
        Set<Investigation<?, ?>> set = byPerpetrator.get(perpetratorUniqueIdentifier);
        return set != null && !set.isEmpty();
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> getInvestigationsByClue(@NotNull Clue<?> clue) {
        Objects.requireNonNull(clue, "clue");
        List<Investigation<?, ?>> out = new ArrayList<>();
        for (Investigation<?, ?> investigation : byId.values()) {
            if (investigation.clues().contains(clue)) {
                out.add(investigation);
            }
        }
        return Collections.unmodifiableCollection(out);
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> getInvestigationsByDetectiveUniqueIdentifier(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        inactivityEvaluator.maybeEvaluate();
        return byDetective.get(detectiveUniqueIdentifier);
    }

    @Override
    public boolean detectiveHasInvestigations(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        return byDetective.contains(detectiveUniqueIdentifier);
    }

    @Override
    public @NotNull Optional<Investigation<?, ?>> getInvestigation(@NotNull UUID investigationUniqueIdentifier) {
        Objects.requireNonNull(investigationUniqueIdentifier, "investigationUniqueIdentifier");
        inactivityEvaluator.maybeEvaluate();
        return Optional.ofNullable(byId.get(investigationUniqueIdentifier));
    }
}
