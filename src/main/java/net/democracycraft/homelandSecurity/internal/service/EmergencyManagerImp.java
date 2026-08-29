package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * In-memory implementation of {@link EmergencyManager}.
 * <p>
 * Stores reports in a concurrent map and returns completed futures. This is intended
 * as a first-stage implementation (no persistence). Later this can be swapped to a DB-backed impl.
 */
public class EmergencyManagerImp implements EmergencyManager {

    private final ConcurrentMap<UUID, EmergencyReportDto> reports = new ConcurrentHashMap<>();

    private final @NotNull HomelandSecurity plugin;

    public EmergencyManagerImp(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @NotNull
    @Override
    public CompletableFuture<@Nullable EmergencyReportDto> submitReport(@NotNull UUID investigationId, @NotNull UUID reporter) {

        Investigation<?,?> investigation;
        try {
            InvestigationManager investigationManager = plugin.getInvestigationManager();
            investigation = investigationManager.getInvestigation(investigationId);
            if (investigation == null) {
                return CompletableFuture.failedFuture(
                        new IllegalArgumentException("Investigation not found: " + investigationId)
                );
            }
        } catch (Exception exception) {
            return CompletableFuture.failedFuture(exception);
        }

        var player = plugin.getServer().getPlayer(reporter);

        InvestigationStatus status = investigation.getStatus();

        if(status.equals(InvestigationStatus.REPORTED)){

            if(player != null){
                player.sendMessage(Component.text("This investigation has already been reported. Nothing will change", NamedTextColor.RED));
            }

            return findReportByInvestigation(investigationId)
                    .map(CompletableFuture::completedFuture)
                    .orElseGet(() -> CompletableFuture.completedFuture(
                            registerAndCreateEmergencyReport(investigationId, reporter)
                    ));
        }

        // Anything past NOT_REPORTED is either already claimed by a detective or closed. Reporting it
        // again would knock the case back to REPORTED and duplicate its report, so it is refused.
        if(!status.equals(InvestigationStatus.NOT_REPORTED)) {
            if(player != null){
                player.sendMessage(rejectionMessage(status));
            }
            return CompletableFuture.completedFuture(null);
        }

        EmergencyReportDto dto = registerAndCreateEmergencyReport(investigationId, reporter);
        investigation.setStatus(InvestigationStatus.REPORTED);
        return CompletableFuture.completedFuture(dto);
    }

    @Contract("_ -> new")
    private @NotNull Component rejectionMessage(@NotNull InvestigationStatus status) {
        return switch (status) {
            case OPEN -> Component.text("A detective is already investigating this case.", NamedTextColor.RED);
            case SEARCHED -> Component.text("This investigation has already been searched!", NamedTextColor.RED);
            case SOLVED -> Component.text("This case has already been solved.", NamedTextColor.RED);
            case COLD -> Component.text("This case has gone cold and can no longer be reported.", NamedTextColor.RED);
            default -> Component.text("This investigation cannot be reported right now.", NamedTextColor.RED);
        };
    }

    @Override
    public @NotNull CompletableFuture<EmergencyReportDto> reissueReport(
            @NotNull UUID investigationId,
            @NotNull UUID reporterId
    ) {
        return findReportByInvestigation(investigationId)
                .map(CompletableFuture::completedFuture)
                .orElseGet(() -> CompletableFuture.completedFuture(
                        registerAndCreateEmergencyReport(investigationId, reporterId)
                ));
    }

    private @NotNull Optional<EmergencyReportDto> findReportByInvestigation(@NotNull UUID investigationId) {
        return reports.values()
                .stream()
                .filter(cachedReport -> cachedReport.investigationId().equals(investigationId))
                .findAny();
    }

    @Contract("_, _ -> new")
    private @NotNull EmergencyReportDto registerAndCreateEmergencyReport(
            @NotNull UUID investigationId,
            @NotNull UUID reporter
    ) {
        UUID reportId = UUID.randomUUID();
        long now = System.currentTimeMillis();
        EmergencyReportDto dto = new EmergencyReportDto(
                reportId,
                investigationId,
                reporter,
                now
        );
        reports.put(reportId, dto);

        return dto;
    }

    @NotNull
    @Override
    public CompletableFuture<Collection<EmergencyReportDto>> getAllReports() {
        return CompletableFuture
                .completedFuture(
                        Collections.unmodifiableCollection(
                                reports.values()
                        )
                );
    }

    @NotNull
    @Override
    public CompletableFuture<EmergencyReportDto> getReport(@NotNull UUID reportId) {
        EmergencyReportDto dto = reports.get(reportId);
        if (dto == null) {
            return CompletableFuture
                    .failedFuture(
                            new IllegalArgumentException(
                                    "Report not found: " + reportId)
                    );
        }
        return CompletableFuture.completedFuture(dto);
    }

    @NotNull
    @Override
    public CompletableFuture<Optional<EmergencyReportDto>> getReportByInvestigation(@NotNull UUID investigationId) {
        return CompletableFuture.completedFuture(findReportByInvestigation(investigationId));
    }

    @NotNull
    @Override
    public CompletableFuture<Void> removeReport(@NotNull UUID reportId) {
        reports.remove(reportId);
        return CompletableFuture.completedFuture(null);
    }

    @NotNull
    @Override
    public CompletableFuture<Void> removeReportsByInvestigation(@NotNull UUID investigationId) {
        // Removes every match: duplicate reports for a single investigation are possible.
        reports.values().removeIf(cachedReport -> cachedReport.investigationId().equals(investigationId));
        return CompletableFuture.completedFuture(null);
    }
}

