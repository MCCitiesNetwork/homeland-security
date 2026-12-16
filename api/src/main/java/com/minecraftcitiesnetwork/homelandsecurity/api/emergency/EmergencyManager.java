package com.minecraftcitiesnetwork.homelandsecurity.api.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Manager for emergency reports ("911").
 * <p>
 * This interface defines a minimal async API for submitting and querying emergency reports.
 */
public interface EmergencyManager {

    /**
     * Submits a player-driven emergency report.
     * <p>
     * Only an investigation that has not been reported yet produces a new report, in which case the
     * investigation is moved to {@link com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus#REPORTED}.
     * An already reported investigation returns its existing report unchanged. Any other status is
     * rejected with a completed empty future, because the case is already claimed or closed and
     * must not be dragged back into the reports menu.
     *
     * @param investigationId the investigation being reported
     * @param reporter        the player submitting the report
     * @return the report, or empty when the investigation cannot be reported
     */
    @NotNull CompletableFuture<Optional<EmergencyReportDto>> submitReport(@NotNull UUID investigationId, @NotNull UUID reporter);

    default @NotNull CompletableFuture<Optional<EmergencyReportDto>> submitReport(@NotNull Investigation<?,?> investigation){
        return submitReport(investigation.uniqueIdentifier(), investigation.victim().uniqueIdentifier());
    }

    /**
     * Re-registers a report for an investigation that has already been moved back to
     * {@link com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus#REPORTED}
     * by the caller.
     * <p>
     * Unlike {@link #submitReport(UUID, UUID)} this performs no status transition and sends no player
     * messages: it exists for system-driven demotion, where the case is handed back to the reports menu
     * because its detective ran out of time rather than because somebody dialled 911.
     *
     * @param investigationId the investigation to re-list
     * @param reporterId      the identity recorded as the reporter (usually the victim)
     * @return the newly created report
     */
    @NotNull CompletableFuture<EmergencyReportDto> reissueReport(@NotNull UUID investigationId, @NotNull UUID reporterId);

    @NotNull CompletableFuture<Collection<EmergencyReportDto>> allReports();

    @NotNull CompletableFuture<EmergencyReportDto> getReport(@NotNull UUID reportId);

    /**
     * Finds the report filed for an investigation, if any.
     * <p>
     * Unlike {@link #getReport(UUID)} a missing report is not an error here: an investigation that was
     * never reported, or whose report was withdrawn when a detective claimed it, is an expected state.
     *
     * @param investigationId the investigation to look up
     * @return the report if one is currently filed
     */
    @NotNull CompletableFuture<Optional<EmergencyReportDto>> getReportByInvestigation(@NotNull UUID investigationId);

    @NotNull CompletableFuture<Void> removeReport(@NotNull UUID reportId);

    /**
     * Withdraws every report filed for an investigation, used when a detective claims the case.
     *
     * @param investigationId the investigation whose reports should be withdrawn
     * @return a future completing once the reports have been removed
     */
    @NotNull CompletableFuture<Void> removeReportsByInvestigation(@NotNull UUID investigationId);

}

