package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for investigations.
 */
public record InvestigationDtoImp(@NotNull UUID uniqueIdentifier,
                                  @NotNull String titlePlainText,
                                  @NotNull String status,
                                  @NotNull TimestampDto createdAt,
                                  @NotNull List<? extends ClueDto> clues,
                                  @NotNull Collection<DetectiveDto> detectives) implements InvestigationDto {

    public InvestigationDtoImp(@NotNull UUID uniqueIdentifier,
                               @NotNull String titlePlainText,
                               @NotNull String status,
                               @NotNull TimestampDto createdAt,
                               @NotNull List<? extends ClueDto> clues,
                               @NotNull Collection<DetectiveDto> detectives) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.titlePlainText = Objects.requireNonNull(titlePlainText, "titlePlainText");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.clues = List.copyOf(Objects.requireNonNull(clues, "clues"));
        this.detectives = List.copyOf(Objects.requireNonNull(detectives, "detectives"));
    }

}
