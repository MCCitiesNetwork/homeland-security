package net.democracycraft.homelandSecurity.api.data.investigation;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;

/**
 * Serializable snapshot of an investigation.
 */
public interface InvestigationDto extends Dto {

    @NotNull java.util.UUID uniqueIdentifier();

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
