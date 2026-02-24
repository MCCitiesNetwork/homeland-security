package net.democracycraft.homelandSecurity.api.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.PoliceRecordDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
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
    @NotNull Collection<Investigation<?, ?>> getCompletedInvestigations();

    /**
     * Gets current investigations where this player is assigned as a detective.
     * <p>
     * Only returns investigations with IN_PROGRESS status.
     * This is derived from InvestigationManager at runtime.
     *
     * @return collection of current investigations
     */
    @NotNull Collection<Investigation<?,?>> getCurrentInvestigations();

    @Override
    @NotNull PoliceRecordDto toDto();
}

