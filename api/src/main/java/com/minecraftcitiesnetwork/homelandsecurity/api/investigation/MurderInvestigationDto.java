package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.CorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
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