package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.database.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationSaveModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;

/**
 * Saves and loads detective assignments from the {@code InvestigationDetective} table.
 */
public final class DetectivesModule implements InvestigationSaveModule {

    private final @NotNull HomelandDatabase database;

    public DetectivesModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /**
     * The stored rows are reconciled against the investigation rather than only appended to: a
     * detective who was dropped, whether by an admin or by the inactivity rules, must not be restored
     * the next time the investigation is loaded. A detective already stored keeps their row, and
     * its progress is brought up to date: written only at assignment, it read back after a restart
     * as whatever the detective had then, usually nothing.
     * <p>
     * Nothing is read or written while the detectives and their progress are the ones last stored.
     */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows storedRows) {
        Map<UUID, Integer> assignedDetectives = StoredCaseRows.detectiveProgress(dto);
        if (storedRows.hasDetectives(assignedDetectives)) {
            return;
        }
        UUID investigationId = dto.uniqueIdentifier();
        DetectiveMapper mapper = session.getMapper(DetectiveMapper.class);
        List<DetectiveEntity> stored = mapper.selectByInvestigation(investigationId);

        Set<UUID> storedDetectives = stored.stream()
                .map(DetectiveEntity::detectiveUniqueIdentifier)
                .collect(Collectors.toSet());

        for (DetectiveEntity row : stored) {
            Integer progress = assignedDetectives.get(row.detectiveUniqueIdentifier());
            if (progress == null) {
                mapper.deleteByAssignment(row.assignmentUniqueIdentifier());
            } else if (progress != row.progress()) {
                mapper.updateProgress(row.assignmentUniqueIdentifier(), progress);
            }
        }

        for (DetectiveDto detective : dto.detectives()) {
            if (storedDetectives.contains(detective.detectiveUniqueIdentifier())) {
                continue;
            }
            mapper.insert(new DetectiveEntity(
                    UUID.randomUUID(),
                    investigationId,
                    detective.detectiveUniqueIdentifier(),
                    detective.progress()));
        }
        storedRows.detectivesWritten(assignedDetectives);
    }

    /** One query for the detectives of every case in scope, handed to each case's builder. */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(DetectiveMapper.class, mapper -> mapper.selectIn(scope))
                .thenApply(DetectivesModule::loaded);
    }

    private static @NotNull Loaded loaded(@NotNull List<DetectiveEntity> rows) {
        return builders -> {
            for (DetectiveEntity row : rows) {
                MurderInvestigationDtoBuilder builder = builders.get(row.investigationUniqueIdentifier());
                if (builder != null) {
                    builder.addDetective(row.detectiveUniqueIdentifier(), row.progress());
                }
            }
        };
    }

    @Override
    public @NotNull String moduleName() {
        return "Detectives";
    }
}
