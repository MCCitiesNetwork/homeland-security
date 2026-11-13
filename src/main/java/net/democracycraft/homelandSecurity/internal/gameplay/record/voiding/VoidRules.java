package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The decisions a void makes that need no server: whether it may run, and what a reinstated case
 * comes back as. {@link RecordVoider} asks these and carries out the answer.
 */
public final class VoidRules {

    private VoidRules() {
    }

    /** What is being done to a void that already exists. */
    public enum ReviewAction {
        /** Running the eraser again for a void whose records were not cleared. */
        CLEAR_RECORDS,
        /** Filing the charges again and deleting the void. */
        REINSTATE,
        /** Deleting a voided case outright. */
        DELETE_CASE,
        /** Marking the void upheld, which takes it off the list to review. */
        UPHOLD
    }

    /** Why a reason may not be used for a void, or empty when it may. Every void says why it was made. */
    public static @NotNull Optional<VoidRefusal> reasonRefusal(@Nullable String reason) {
        return isBlank(reason) ? Optional.of(VoidRefusal.REASON_BLANK) : Optional.empty();
    }

    /**
     * Why a case may not be voided, or empty when it may.
     *
     * @param live   whether the investigation manager holds exactly this copy of the case. A voided
     *               or deleted case is unloaded, so it is not live either
     * @param voided whether the case already has a case void
     */
    public static @NotNull Optional<VoidRefusal> caseRefusal(boolean live, boolean voided) {
        if (voided) {
            return Optional.of(VoidRefusal.ALREADY_VOIDED);
        }
        if (!live) {
            return Optional.of(VoidRefusal.CASE_NOT_LOADED);
        }
        return Optional.empty();
    }

    /**
     * Why a charge may not be voided, or empty when it may. A charge the preview finds nothing of -
     * removed already, settled, or erased by an earlier void - has nothing to take off.
     */
    public static @NotNull Optional<VoidRefusal> chargeRefusal(@Nullable String reason,
            @NotNull CaseRecordEraser.Preview preview, @NotNull UUID chargeUuid) {
        Optional<VoidRefusal> refused = reasonRefusal(reason);
        if (refused.isPresent()) {
            return refused;
        }
        if (chargeIn(preview, chargeUuid).isEmpty()) {
            return Optional.of(VoidRefusal.NOTHING_TO_TAKE_OFF);
        }
        return Optional.empty();
    }

    /**
     * Why an action on a void may not run, or empty when it may.
     * <p>
     * Reinstating and deleting wait for the records to be cleared. Reinstating a void whose charges
     * may still be on the records would file them twice, and deleting the case would leave them
     * pointing at a case that is gone. Upholding waits for them too, and a void is upheld once.
     *
     * @param current the void as the registry holds it now, or empty when it is gone
     */
    public static @NotNull Optional<VoidRefusal> reviewRefusal(@NotNull Optional<RecordVoid> current,
            @NotNull ReviewAction action) {
        if (current.isEmpty()) {
            return Optional.of(VoidRefusal.NOT_VOIDED);
        }
        RecordVoid recordVoid = current.get();
        return switch (action) {
            case CLEAR_RECORDS -> recordVoid.recordsErased()
                    ? Optional.of(VoidRefusal.RECORDS_ALREADY_CLEARED) : Optional.empty();
            case REINSTATE -> recordVoid.recordsErased()
                    ? Optional.empty() : Optional.of(VoidRefusal.RECORDS_NOT_CLEARED);
            case DELETE_CASE -> {
                if (recordVoid.kind() != VoidKind.CASE) {
                    yield Optional.of(VoidRefusal.NOT_A_CASE_VOID);
                }
                yield recordVoid.recordsErased() ? Optional.empty() : Optional.of(VoidRefusal.RECORDS_NOT_CLEARED);
            }
            case UPHOLD -> {
                if (recordVoid.isUpheld()) {
                    yield Optional.of(VoidRefusal.ALREADY_UPHELD);
                }
                yield recordVoid.recordsErased() ? Optional.empty() : Optional.of(VoidRefusal.RECORDS_NOT_CLEARED);
            }
        };
    }

    /**
     * The status a reinstated case comes back with. A status that needs a live scene becomes
     * {@link InvestigationStatus#COLD}: the void tore the scene, corpse and minigame down, and
     * reinstating does not rebuild them.
     */
    public static @NotNull InvestigationStatus reinstatedStatus(@NotNull InvestigationStatus status) {
        return status.requiresActiveScene() ? InvestigationStatus.COLD : status;
    }

    /** The charge as the preview would erase it, or empty when the preview does not erase it. */
    public static @NotNull Optional<VoidedCharge> chargeIn(@NotNull CaseRecordEraser.Preview preview,
            @NotNull UUID chargeUuid) {
        return preview.plans().stream()
                .flatMap(plan -> plan.chargesErased().stream())
                .filter(charge -> charge.changeUuid().equals(chargeUuid))
                .findFirst()
                .map(VoidedCharge::of);
    }

    /** Every player the charges were on, each once, in the order first met. */
    public static @NotNull Set<UUID> criminals(@NotNull Collection<VoidedCharge> charges) {
        Set<UUID> criminals = new LinkedHashSet<>();
        charges.forEach(charge -> criminals.add(charge.criminal()));
        return criminals;
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.isBlank();
    }
}
