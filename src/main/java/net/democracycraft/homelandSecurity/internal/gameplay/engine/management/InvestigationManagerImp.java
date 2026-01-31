package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class InvestigationManagerImp implements InvestigationManager {

    private InvestigationPersistenceService persistence;

    private final Map<UUID, Investigation<?, ?>> byId = new ConcurrentHashMap<>();
    private final Map<UUID, Set<Investigation<?, ?>>> byVictim = new ConcurrentHashMap<>();
    private final Map<UUID, Set<Investigation<?, ?>>> byPerpetrator = new ConcurrentHashMap<>();

    /**
     * Type index keyed by any Investigation type (concrete class, superclass or interface).
     * <p>
     * When an investigation is added, it gets registered under all related types in its hierarchy.
     */
    private final Map<Class<? extends Investigation<?, ?>>, Set<Investigation<?, ?>>> byType = new ConcurrentHashMap<>();

    public void setPersistence(InvestigationPersistenceService persistence) {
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
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");

        InvestigationPersistenceService investigationPersistenceService = this.persistence;
        if (investigationPersistenceService == null) {
            return CompletableFuture.completedFuture(null);
        }

        try {
            if (investigation instanceof MurderInvestigation murder) {
                return investigationPersistenceService.saveAsync(murder.toDto())
                        .exceptionally(ex -> {
                            System.err.println("[HomelandSecurity] Failed to persist investigation " + investigation.getUniqueIdentifier() + ": " + ex);
                            return null;
                        });
            }
        } catch (Throwable t) {
            System.err.println("[HomelandSecurity] Persistence threw for investigation " + investigation.getUniqueIdentifier() + ": " + t);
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
        UUID victimId = investigation.getVictim() == null ? null : investigation.getVictim().uniqueIdentifier();
        if (victimId != null) {
            byVictim.computeIfAbsent(victimId, k -> ConcurrentHashMap.newKeySet()).add(investigation);
        }

        // Perpetrator index
        for (Object perpetratorObj : investigation.getPerpetrators()) {
            if (!(perpetratorObj instanceof Perpetrator perpetrator)) continue;
            UUID perpId = perpetrator.uniqueIdentifier();
            if (perpId != null) {
                byPerpetrator.computeIfAbsent(perpId, k -> ConcurrentHashMap.newKeySet()).add(investigation);
            }
        }

        // Type index: register under the whole hierarchy (class/superclasses/interfaces)
        for (Class<? extends Investigation<?, ?>> type : findAllInvestigationTypes(investigation.getClass())) {
            byType.computeIfAbsent(type, k -> ConcurrentHashMap.newKeySet()).add(investigation);
        }

        // Persist asynchronously (never block the server thread).
        if (persist) {
            saveAsync(investigation);
        }
    }

    @Override
    public void removeInvestigation(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        UUID id = investigation.getUniqueIdentifier();
        if (id == null) return;

        Investigation<?, ?> current = byId.get(id);
        if (current == null) return;

        byId.remove(id);
        removeFromIndexes(current);
    }

    private void removeFromIndexes(@NotNull Investigation<?, ?> investigation) {
        // Victim
        UUID victimId = investigation.getVictim() == null ? null : investigation.getVictim().uniqueIdentifier();
        if (victimId != null) {
            Set<Investigation<?, ?>> set = byVictim.get(victimId);
            if (set != null) {
                set.remove(investigation);
                if (set.isEmpty()) byVictim.remove(victimId);
            }
        }

        // Perpetrators
        for (Object perpetratorObj : investigation.getPerpetrators()) {
            if (!(perpetratorObj instanceof Perpetrator perpetrator)) continue;
            UUID perpId = perpetrator.uniqueIdentifier();
            if (perpId != null) {
                Set<Investigation<?, ?>> set = byPerpetrator.get(perpId);
                if (set != null) {
                    set.remove(investigation);
                    if (set.isEmpty()) byPerpetrator.remove(perpId);
                }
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
