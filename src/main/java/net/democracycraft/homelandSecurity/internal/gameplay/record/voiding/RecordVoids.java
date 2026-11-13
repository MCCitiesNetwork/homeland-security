package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Every void, held in memory. It backs the review list and the check that a case is already voided.
 * <p>
 * Filled whole at boot; {@code record_voids} is small. Main thread only.
 */
public final class RecordVoids {

    private final Map<UUID, RecordVoid> byId = new HashMap<>();

    /** The cases voided as a whole, kept in step with {@link #byId} so the check is one lookup. */
    private final Set<UUID> voidedCaseIds = new HashSet<>();

    /** Every void, in no order: the Voided list's query sorts what it shows. */
    public @NotNull Collection<RecordVoid> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    /** How many voids nobody has marked upheld: what the Voided list opens on. */
    public int toReviewCount() {
        return (int) byId.values().stream().filter(VoidShowing.TO_REVIEW::shows).count();
    }

    public @NotNull Optional<RecordVoid> find(@NotNull UUID voidUuid) {
        return Optional.ofNullable(byId.get(voidUuid));
    }

    /** Whether the case was voided as a whole. A charge void leaves its case live, so it does not count. */
    public boolean isCaseVoided(@NotNull UUID caseId) {
        return voidedCaseIds.contains(caseId);
    }

    /** Adds a void, or replaces the one with the same id. */
    public void put(@NotNull RecordVoid recordVoid) {
        remove(recordVoid.voidUuid());
        byId.put(recordVoid.voidUuid(), recordVoid);
        if (isCaseVoid(recordVoid)) {
            voidedCaseIds.add(recordVoid.caseId());
        }
    }

    /**
     * Replaces the void with the same id, only if it is still held. A void reinstated while it was
     * being changed elsewhere stays gone rather than being put back.
     *
     * @return whether it was replaced
     */
    public boolean replaceIfPresent(@NotNull RecordVoid recordVoid) {
        if (!byId.containsKey(recordVoid.voidUuid())) {
            return false;
        }
        put(recordVoid);
        return true;
    }

    public void remove(@NotNull UUID voidUuid) {
        RecordVoid removed = byId.remove(voidUuid);
        if (removed != null && isCaseVoid(removed) && byId.values().stream()
                .noneMatch(other -> isCaseVoid(other) && removed.caseId().equals(other.caseId()))) {
            voidedCaseIds.remove(removed.caseId());
        }
    }

    /**
     * Forgets every void, case or charge, of a case that was deleted: what the foreign key's cascade
     * does to the stored rows.
     */
    public void removeCase(@NotNull UUID caseId) {
        byId.values().removeIf(recordVoid -> caseId.equals(recordVoid.caseId()));
        voidedCaseIds.remove(caseId);
    }

    /** Forgets every void and holds exactly these. */
    public void replaceAll(@NotNull Collection<RecordVoid> voids) {
        byId.clear();
        voidedCaseIds.clear();
        voids.forEach(this::put);
    }

    private static boolean isCaseVoid(@NotNull RecordVoid recordVoid) {
        return recordVoid.kind() == VoidKind.CASE && recordVoid.caseId() != null;
    }
}
