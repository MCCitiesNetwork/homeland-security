package com.minecraftcitiesnetwork.homelandsecurity.api.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Represents a police record for a player.
 * <p>
 * Tracks the player's work as a detective, including completed investigations.
 */
public interface PoliceRecord extends PlayerRecord {

    /**
     * Gets completed investigations where this player was assigned as a detective.
     * <p>
     * Only returns investigations with COMPLETED status.
     * This is derived from InvestigationManager at runtime.
     *
     * @return collection of completed investigations
     */
    @NotNull Collection<Investigation<?, ?>> completedInvestigations();

    /**
     * Gets current investigations where this player is assigned as a detective.
     * <p>
     * Only returns investigations with IN_PROGRESS status.
     * This is derived from InvestigationManager at runtime.
     *
     * @return collection of current investigations
     */
    @NotNull Collection<Investigation<?,?>> currentInvestigations();

    @Override
    @NotNull PoliceRecordDto toDto();
}

