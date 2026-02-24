package net.democracycraft.homelandSecurity.internal.data.investigation;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Immutable DTO implementation for murder investigations.
 */
public record MurderInvestigationDtoImp(UUID uniqueIdentifier,
                                       String titlePlainText,
                                       String status,
                                       TimestampDto createdAt,
                                       List<? extends ClueDto> clues,
                                       Collection<DetectiveDto> detectives,
                                       CorpseDto corpse,
                                       boolean selfDefence,
                                       FightDto fight,
                                       DeathCause deathCause) implements MurderInvestigationDto {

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

    @Override
    public @NotNull CorpseDto corpse() {
        return corpse;
    }

    @Override
    public boolean selfDefence() {
        return selfDefence;
    }

    public @NotNull FightDto fight() {
        return fight;
    }

    @Override
    public @NotNull DeathCause deathCause() {
        return deathCause;
    }

    @Override
    public @NotNull Collection<DetectiveDto> detectives() {
        return detectives;
    }
}
