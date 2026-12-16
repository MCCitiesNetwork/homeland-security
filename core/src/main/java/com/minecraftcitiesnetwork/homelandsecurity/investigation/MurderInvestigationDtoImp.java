package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.CorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for murder investigations.
 */
public record MurderInvestigationDtoImp(@NotNull UUID uniqueIdentifier,
                                       @NotNull String titlePlainText,
                                       @NotNull String status,
                                       @NotNull TimestampDto createdAt,
                                       @NotNull List<? extends ClueDto> clues,
                                       @NotNull Collection<DetectiveDto> detectives,
                                       @NotNull CorpseDto corpse,
                                       boolean selfDefence,
                                       @NotNull FightDto fight,
                                       @NotNull DeathCause deathCause) implements MurderInvestigationDto {

    public MurderInvestigationDtoImp(@NotNull UUID uniqueIdentifier,
                                     @NotNull String titlePlainText,
                                     @NotNull String status,
                                     @NotNull TimestampDto createdAt,
                                     @NotNull List<? extends ClueDto> clues,
                                     @NotNull Collection<DetectiveDto> detectives,
                                     @NotNull CorpseDto corpse,
                                     boolean selfDefence,
                                     @NotNull FightDto fight,
                                     @NotNull DeathCause deathCause) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.titlePlainText = Objects.requireNonNull(titlePlainText, "titlePlainText");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.clues = List.copyOf(Objects.requireNonNull(clues, "clues"));
        this.detectives = List.copyOf(Objects.requireNonNull(detectives, "detectives"));
        this.corpse = Objects.requireNonNull(corpse, "corpse");
        this.selfDefence = selfDefence;
        this.fight = Objects.requireNonNull(fight, "fight");
        this.deathCause = Objects.requireNonNull(deathCause, "deathCause");
    }

}
