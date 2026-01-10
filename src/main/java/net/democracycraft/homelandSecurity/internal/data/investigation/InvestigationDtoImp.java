package net.democracycraft.homelandSecurity.internal.data.investigation;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.InvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for investigations.
 */
public record InvestigationDtoImp(UUID uniqueIdentifier,
                                  String titlePlainText,
                                  String status,
                                  TimestampDto createdAt,
                                  List<? extends ClueDto> clues) implements InvestigationDto {

    public InvestigationDtoImp(@NotNull UUID uniqueIdentifier,
                               @NotNull String titlePlainText,
                               @NotNull String status,
                               @NotNull TimestampDto createdAt,
                               @NotNull List<? extends ClueDto> clues) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.titlePlainText = Objects.requireNonNull(titlePlainText, "titlePlainText");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.clues = List.copyOf(Objects.requireNonNull(clues, "clues"));
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull String titlePlainText() {
        return titlePlainText;
    }

    @Override
    public @NotNull String status() {
        return status;
    }

    @Override
    public @NotNull TimestampDto createdAt() {
        return createdAt;
    }

    @Override
    public @NotNull List<? extends ClueDto> clues() {
        return clues;
    }
}
