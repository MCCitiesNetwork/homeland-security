package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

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

    private final @NotNull ConcurrentMap<UUID, EmergencyReportDto> reports = new ConcurrentHashMap<>();

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<InvestigationManager> investigationManagerSupplier;

    public EmergencyManagerImp(@NotNull Plugin plugin, @NotNull Supplier<InvestigationManager> investigationManagerSupplier) {
        this.plugin = plugin;
        this.investigationManagerSupplier = investigationManagerSupplier;
    }

    @NotNull
    @Override
    public CompletableFuture<Optional<EmergencyReportDto>> submitReport(@NotNull UUID investigationId, @NotNull UUID reporter) {

        Investigation<?,?> investigation;
        try {
            InvestigationManager investigationManager = investigationManagerSupplier.get();
            Optional<Investigation<?, ?>> found = investigationManager.getInvestigation(investigationId);
            if (found.isEmpty()) {
                return CompletableFuture.failedFuture(
                        new IllegalArgumentException("Investigation not found: " + investigationId)
                );
            }
            investigation = found.orElseThrow();
        } catch (Exception exception) {
            return CompletableFuture.failedFuture(exception);
        }

        var player = plugin.getServer().getPlayer(reporter);

        InvestigationStatus status = investigation.status();

        if(status.equals(InvestigationStatus.REPORTED)){

            if(player != null){
                Messages.send(player, MessageKeys.INVESTIGATION_ALREADY_REPORTED);
            }

            return findReportByInvestigation(investigationId)
                    .map(report -> CompletableFuture.completedFuture(Optional.of(report)))
                    .orElseGet(() -> CompletableFuture.completedFuture(
                            Optional.of(registerAndCreateEmergencyReport(investigationId, reporter))
                    ));
        }

        // Anything past NOT_REPORTED is either already claimed by a detective or closed. Reporting it
        // again would knock the case back to REPORTED and duplicate its report, so it is refused.
        if(!status.equals(InvestigationStatus.NOT_REPORTED)) {
            if(player != null){
                player.sendMessage(rejectionMessage(status));
            }
            return CompletableFuture.completedFuture(Optional.empty());
        }

        EmergencyReportDto dto = registerAndCreateEmergencyReport(investigationId, reporter);
        investigation.setStatus(InvestigationStatus.REPORTED);
        return CompletableFuture.completedFuture(Optional.of(dto));
    }

    private @NotNull Component rejectionMessage(@NotNull InvestigationStatus status) {
        return Messages.of(switch (status) {
            case OPEN -> MessageKeys.EMERGENCY_REJECT_OPEN;
            case SEARCHED -> MessageKeys.EMERGENCY_REJECT_SEARCHED;
            case SOLVED -> MessageKeys.EMERGENCY_REJECT_SOLVED;
            case COLD -> MessageKeys.EMERGENCY_REJECT_COLD;
            default -> MessageKeys.EMERGENCY_REJECT_OTHER;
        });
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
    public CompletableFuture<Collection<EmergencyReportDto>> allReports() {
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

