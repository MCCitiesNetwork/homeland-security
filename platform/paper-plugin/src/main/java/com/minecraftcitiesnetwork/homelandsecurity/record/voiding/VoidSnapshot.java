package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordErasure;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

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
     * The snapshot of a void about to run, of a case or of a charge that came from one.
     *
     * @param now     when the void is made
     * @param preview what the eraser is about to take off
     */
    public static @NotNull VoidSnapshot of(@NotNull UUID voidUuid, @NotNull VoidKind kind, @NotNull UUID caseId,
            long now, @NotNull UUID voidedBy, @NotNull String reason, @NotNull CaseRecordEraser.Preview preview) {
        Tally tally = Tally.of(preview);
        RecordVoid header = new RecordVoid(voidUuid, kind, caseId, now, voidedBy, reason, false, tally.charges.size(),
                tally.criminals, tally.jailings, preview.released(), tally.fineCents);
        return new VoidSnapshot(header, tally.charges);
    }

    /**
     * The snapshot of a void of a charge filed by hand, which came from no case.
     *
     * @param now     when the void is made
     * @param preview what the eraser is about to take off
     */
    public static @NotNull VoidSnapshot of(@NotNull UUID voidUuid, @NotNull VoidKind kind, long now,
            @NotNull UUID voidedBy, @NotNull String reason, @NotNull CaseRecordEraser.Preview preview) {
        Tally tally = Tally.of(preview);
        RecordVoid header = new RecordVoid(voidUuid, kind, now, voidedBy, reason, false, tally.charges.size(),
                tally.criminals, tally.jailings, preview.released(), tally.fineCents);
        return new VoidSnapshot(header, tally.charges);
    }

    /** What a preview holds, counted the way a void writes it. */
    private record Tally(@NotNull List<VoidedCharge> charges, @NotNull Set<UUID> criminals, int jailings, long fineCents) {

        static @NotNull Tally of(@NotNull CaseRecordEraser.Preview preview) {
            List<CaseRecordErasure.Plan> plans = preview.plans();
            List<VoidedCharge> charges = plans.stream()
                    .flatMap(plan -> plan.chargesErased().stream())
                    .map(VoidedCharge::of)
                    .toList();
            Set<UUID> criminals = charges.stream().map(VoidedCharge::criminal).collect(Collectors.toSet());
            int jailings = plans.stream().mapToInt(CaseRecordErasure.Plan::jailingsDeleted).sum();
            long fineCents = plans.stream().mapToLong(CaseRecordErasure.Plan::fineCentsCancelled).sum();
            return new Tally(charges, criminals, jailings, fineCents);
        }
    }
}
