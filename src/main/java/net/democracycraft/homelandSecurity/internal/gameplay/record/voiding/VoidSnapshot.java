package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordErasure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What a void writes, worked out from the eraser's preview before anything is erased.
 * <p>
 * The eraser takes the charges off the records, so once it has run nothing else holds them. The
 * snapshot has to be built first, from the same preview the eraser will act on.
 *
 * @param header  the void itself, with its records not yet erased
 * @param charges every charge the preview erases, plan by plan, each plan's oldest first
 */
public record VoidSnapshot(@NotNull RecordVoid header, @NotNull List<VoidedCharge> charges) {

    public VoidSnapshot {
        charges = List.copyOf(charges);
    }

    /**
     * The snapshot of a void about to run.
     *
     * @param now     when the void is made
     * @param preview what the eraser is about to take off
     */
    public static @NotNull VoidSnapshot of(@NotNull UUID voidUuid, @NotNull VoidKind kind, @Nullable UUID caseId,
            long now, @NotNull UUID voidedBy, @NotNull String reason, @NotNull CaseRecordEraser.Preview preview) {
        List<VoidedCharge> charges = new ArrayList<>();
        Set<UUID> criminals = new HashSet<>();
        int jailings = 0;
        long fineCents = 0L;
        for (CaseRecordErasure.Plan plan : preview.plans()) {
            for (WantedLevelHistoryEntryDto charge : plan.chargesErased()) {
                VoidedCharge voided = VoidedCharge.of(charge);
                charges.add(voided);
                criminals.add(voided.criminal());
            }
            jailings += plan.jailingsDeleted();
            fineCents += plan.fineCentsCancelled();
        }
        RecordVoid header = new RecordVoid(voidUuid, kind, caseId, now, voidedBy, reason, false, charges.size(),
                criminals, jailings, preview.released(), fineCents);
        return new VoidSnapshot(header, charges);
    }
}
