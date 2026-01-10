package net.democracycraft.homelandSecurity.api.data.investigation;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import org.jetbrains.annotations.NotNull;

/**
 * Investigation DTO for murders.
 */
public interface MurderInvestigationDto extends InvestigationDto {

    /**
     * Corpse clue snapshot.
     */
    @NotNull CorpseDto corpse();

    /**
     * Whether the death was considered self-defence.
     */
    boolean selfDefence();

    /**
     * Fight snapshot (attacks timeline) associated with this investigation.
     */
    @NotNull FightDto fight();

    /**
     * Cause of death.
     */
    @NotNull DeathCause deathCause();
}