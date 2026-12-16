package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Serializable snapshot of an investigation.
 */
public interface InvestigationDto extends Dto {

    @NotNull UUID uniqueIdentifier();

    @NotNull String titlePlainText();

    @NotNull String status();

    @NotNull TimestampDto createdAt();

    @NotNull List<? extends ClueDto> clues();

    /**
     * Gets the detectives assigned to this investigation with their progress.
     *
     * @return collection of detective DTOs
     */
    @NotNull Collection<DetectiveDto> detectives();
}
