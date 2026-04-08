package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationCreateEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class InvestigationManagerImp implements InvestigationManager {

    private final InvestigationPersistenceService persistence;

    private final Map<UUID, Investigation<?, ?>> byId = new ConcurrentHashMap<>();
    private final Map<UUID, Set<Investigation<?, ?>>> byVictim = new ConcurrentHashMap<>();
    private final Map<UUID, Set<Investigation<?, ?>>> byPerpetrator = new ConcurrentHashMap<>();

    /**
     * Type index keyed by any Investigation type (concrete class, superclass or interface).
     * <p>
     * When an investigation is added, it gets registered under all related types in its hierarchy.
     */
    private final Map<Class<? extends Investigation<?, ?>>, Set<Investigation<?, ?>>> byType = new ConcurrentHashMap<>();

    /**
     * Creates an InvestigationManager without persistence support.
     */
    public InvestigationManagerImp() {
        this(null);
    }

    /**
     * Creates an InvestigationManager with optional persistence support.
     *
     * @param persistence the persistence service, or null to disable persistence
     */
    public InvestigationManagerImp(@Nullable InvestigationPersistenceService persistence) {
        this.persistence = persistence;
    }

    @NotNull
    @Override
    public Collection<Investigation<?, ?>> getInvestigations() {
        return List.copyOf(byId.values());
    }

    @NotNull
    @Override
    @SuppressWarnings("unchecked")
    public <InvestigationType extends Investigation<?, ?>> Collection<InvestigationType> getInvestigationsByType(@NotNull Class<InvestigationType> investigationTypeClass) {
        Objects.requireNonNull(investigationTypeClass, "investigationTypeClass");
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

        InvestigationPersistenceService investigationPersistenceService = this.persistence;
        if (investigationPersistenceService == null) {
            return CompletableFuture.completedFuture(null);
        }

        try {
            if (investigation instanceof MurderInvestigation murder) {
                return investigationPersistenceService.saveAsync(murder.toDto())
                        .exceptionally(ex -> {
                            net.democracycraft.homelandSecurity.HomelandSecurity.getInstance().getLogger().severe("[HomelandSecurity] Failed to persist investigation " + investigation.getUniqueIdentifier() + ": " + ex);
                            return null;
                        });
            }
        } catch (Throwable t) {
            net.democracycraft.homelandSecurity.HomelandSecurity.getInstance().getLogger().severe("[HomelandSecurity] Persistence threw for investigation " + investigation.getUniqueIdentifier() + ": " + t);
        }

        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void addInvestigation(@NotNull Investigation<?, ?> investigation) {
        addInvestigation(investigation, true);
    }

    /**
     * Adds an investigation to in-memory indexes.
     *
     * @param persist if true, the investigation will be persisted asynchronously.
     */
    public void addInvestigation(@NotNull Investigation<?, ?> investigation, boolean persist) {
        Objects.requireNonNull(investigation, "investigation");
        UUID id = Objects.requireNonNull(investigation.getUniqueIdentifier(), "investigation.getUniqueIdentifier()");

        Investigation<?, ?> previous = byId.put(id, investigation);
        if (previous != null) {
            removeFromIndexes(previous);
        }

        // Victim index
        investigation.getVictim();
        UUID victimId = investigation.getVictim().getUniqueIdentifier();
        byVictim.computeIfAbsent(victimId, k -> ConcurrentHashMap.newKeySet()).add(investigation);

        // Perpetrator index
        for (Object perpetratorObj : investigation.getPerpetrators()) {
            if (!(perpetratorObj instanceof Perpetrator perpetrator)) continue;
            UUID perpId = perpetrator.getUniqueIdentifier();
            byPerpetrator.computeIfAbsent(perpId, k -> ConcurrentHashMap.newKeySet()).add(investigation);
        }

        // Type index: register under the whole hierarchy (class/superclasses/interfaces)
        for (Class<? extends Investigation<?, ?>> type : findAllInvestigationTypes(investigation.getClass())) {
            byType.computeIfAbsent(type, k -> ConcurrentHashMap.newKeySet()).add(investigation);
        }

        // Persist asynchronously (never block the server thread).
        if (persist) {
            saveInDatabase(investigation);
            // Fire event only for new investigations (not when loading from database)
            Bukkit.getPluginManager().callEvent(new InvestigationCreateEvent(investigation, null));
        }
    }

    @Override
    public void removeInvestigation(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        UUID id = investigation.getUniqueIdentifier();

        Investigation<?, ?> current = byId.get(id);
        if (current == null) return;

        byId.remove(id);
        removeFromIndexes(current);
    }

    private void removeFromIndexes(@NotNull Investigation<?, ?> investigation) {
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
        List<Investigation<?, ?>> out = new ArrayList<>();
        for (Investigation<?, ?> investigation : byId.values()) {
            if (investigation.isDetective(detectiveUniqueIdentifier)) {
                out.add(investigation);
            }
        }
        return Collections.unmodifiableCollection(out);
    }

    @Override
    public boolean detectiveHasInvestigations(@NotNull UUID detectiveUniqueIdentifier) {
        Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        for (Investigation<?, ?> investigation : byId.values()) {
            if (investigation.isDetective(detectiveUniqueIdentifier)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    @Override
    public Investigation<?, ?> getInvestigation(@NotNull UUID investigationUniqueIdentifier) {
        Objects.requireNonNull(investigationUniqueIdentifier, "investigationUniqueIdentifier");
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
