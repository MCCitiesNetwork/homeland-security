package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationCreateEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.DetectiveInactivityEvaluator;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.InvestigationImp;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class InvestigationManagerImp implements InvestigationManager {

    private final InvestigationPersistenceService<MurderInvestigationDto> persistence;

    private final DetectiveInvestigationIndex byDetective = new DetectiveInvestigationIndex();

    private final Map<UUID, Investigation<?, ?>> byId = new ConcurrentHashMap<>();
    private final Map<UUID, Set<Investigation<?, ?>>> byVictim = new ConcurrentHashMap<>();

    /** Cases deleted this session; their saves are refused so no async chain can resurrect them. */
    private final Set<UUID> deletedInvestigationIds = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Set<Investigation<?, ?>>> byPerpetrator = new ConcurrentHashMap<>();
    private final HomelandSecurity plugin;
    /**
     * Type index keyed by any Investigation type (concrete class, superclass or interface).
     * <p>
     * When an investigation is added, it gets registered under all related types in its hierarchy.
     */
    private final Map<Class<? extends Investigation<?, ?>>, Set<Investigation<?, ?>>> byType = new ConcurrentHashMap<>();

    /**
     * Takes cases away from detectives who sat on them. Driven by the lookups below instead of a
     * scheduled task, and internally throttled, so ordinary reads stay cheap.
     */
    private final DetectiveInactivityEvaluator inactivityEvaluator;

    /**
     * Creates an InvestigationManager without persistence support.
     */
    public InvestigationManagerImp(@NotNull HomelandSecurity plugin) {
        this(null, plugin);
    }

    /**
     * Creates an InvestigationManager with optional persistence support.
     *
     * @param persistence the persistence service, or null to disable persistence
     */
    public InvestigationManagerImp(@Nullable InvestigationPersistenceService<MurderInvestigationDto> persistence, @NotNull HomelandSecurity plugin) {
        this.persistence = persistence;
        this.plugin = plugin;
        // Reads the index directly: going through getInvestigations() would re-enter the evaluator.
        this.inactivityEvaluator = new DetectiveInactivityEvaluator(plugin, () -> List.copyOf(byId.values()));
    }

    /**
     * @return the inactivity evaluator driven by this manager's lookups.
     */
    public @NotNull DetectiveInactivityEvaluator getInactivityEvaluator() {
        return inactivityEvaluator;
    }

    @NotNull
    @Override
    public Collection<Investigation<?, ?>> getInvestigations() {
        inactivityEvaluator.maybeEvaluate();
        return List.copyOf(byId.values());
    }

    /**
     * Every case held now, as a live view rather than {@link #getInvestigations()}'s copy, for a count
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
    public <InvestigationType extends Investigation<?, ?>> Collection<InvestigationType> getInvestigationsByType(@NotNull Class<InvestigationType> investigationTypeClass) {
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
        if (deletedInvestigationIds.contains(investigation.getUniqueIdentifier())) {
            return CompletableFuture.completedFuture(null);
        }

        InvestigationPersistenceService<MurderInvestigationDto> investigationPersistenceService = this.persistence;
        if (investigationPersistenceService == null) {
            StyledLog.warn(plugin.getComponentLogger(), "Investigations", "Cannot save investigation - persistence service is null");
            return CompletableFuture.completedFuture(null);
        }
        if (!plugin.isEnabled()) {
            return CompletableFuture.completedFuture(null);
        }

        try {
            if (investigation instanceof MurderInvestigation murder) {
                // Not logged: every progress award, status change and detective assignment saves.
                return investigationPersistenceService.saveAsync(murder.toDto())
                        .exceptionally(ex -> {
                            StyledLog.error(plugin.getComponentLogger(), "Investigations", "Failed to persist investigation " + investigation.getUniqueIdentifier() + ": " + ex);
                            return null;
                        });
            }
        } catch (Throwable t) {
            StyledLog.error(plugin.getComponentLogger(), "Investigations", "Persistence threw for investigation " + investigation.getUniqueIdentifier() + ": " + t);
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
        UUID id = Objects.requireNonNull(investigation.getUniqueIdentifier(), "investigation.getUniqueIdentifier()");

        Investigation<?, ?> previous = byId.put(id, investigation);
        if (previous != null) {
            removeFromIndexes(previous);
        }

        // Victim index
        investigation.getVictim();
        UUID victimId = investigation.getVictim().getUniqueIdentifier();
        byVictim.computeIfAbsent(victimId, _ -> ConcurrentHashMap.newKeySet()).add(investigation);

        // Perpetrator index
        for (Object perpetratorObj : investigation.getPerpetrators()) {
            if (!(perpetratorObj instanceof Perpetrator perpetrator)) continue;
            UUID perpId = perpetrator.getUniqueIdentifier();
            byPerpetrator.computeIfAbsent(perpId, _ -> ConcurrentHashMap.newKeySet()).add(investigation);
        }

        // Type index: register under the whole hierarchy (class/superclasses/interfaces)
        for (Class<? extends Investigation<?, ?>> type : findAllInvestigationTypes(investigation.getClass())) {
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
            Bukkit.getPluginManager().callEvent(new InvestigationCreateEvent(investigation, null));
        }
    }

    @Override
    public synchronized void removeInvestigation(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        UUID id = investigation.getUniqueIdentifier();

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
        UUID id = investigation.getUniqueIdentifier();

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
        return byId.get(investigation.getUniqueIdentifier()) == investigation;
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
        investigation.getVictim();
        UUID victimId = investigation.getVictim().getUniqueIdentifier();
        {
            Set<Investigation<?, ?>> set = byVictim.get(victimId);
            if (set != null) {
                set.remove(investigation);
                if (set.isEmpty()) byVictim.remove(victimId);
            }
        }

        // Perpetrators
        for (Object perpetratorObj : investigation.getPerpetrators()) {
            if (!(perpetratorObj instanceof Perpetrator perpetrator)) continue;
            UUID perpId = perpetrator.getUniqueIdentifier();
            Set<Investigation<?, ?>> set = byPerpetrator.get(perpId);
            if (set != null) {
                set.remove(investigation);
                if (set.isEmpty()) byPerpetrator.remove(perpId);
            }
        }

        // Types
        for (Class<? extends Investigation<?, ?>> type : findAllInvestigationTypes(investigation.getClass())) {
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
    public @NotNull Collection<Investigation<?, ?>> getInvestigationsByClue(@NonNull Clue<?> clue) {
        Objects.requireNonNull(clue, "clue");
        List<Investigation<?, ?>> out = new ArrayList<>();
        for (Investigation<?, ?> investigation : byId.values()) {
            if (investigation.getClues().contains(clue)) {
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

    @Nullable
    @Override
    public Investigation<?, ?> getInvestigation(@NotNull UUID investigationUniqueIdentifier) {
        Objects.requireNonNull(investigationUniqueIdentifier, "investigationUniqueIdentifier");
        inactivityEvaluator.maybeEvaluate();
        return byId.get(investigationUniqueIdentifier);
    }

    @SuppressWarnings("unchecked")
    private @NotNull Set<Class<? extends Investigation<?, ?>>> findAllInvestigationTypes(Class<?> clazz) {
        Set<Class<? extends Investigation<?, ?>>> types = new HashSet<>();

        while (clazz != null && Investigation.class.isAssignableFrom(clazz)) {
            types.add((Class<? extends Investigation<?, ?>>) clazz);

            for (Class<?> iface : clazz.getInterfaces()) {
                if (Investigation.class.isAssignableFrom(iface)) {
                    types.add((Class<? extends Investigation<?, ?>>) iface);
                    types.addAll(findAllInvestigationTypes(iface));
                }
            }

            clazz = clazz.getSuperclass();
        }

        return types;
    }
}
