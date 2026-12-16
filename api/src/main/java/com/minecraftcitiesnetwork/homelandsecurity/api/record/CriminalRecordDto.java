package com.minecraftcitiesnetwork.homelandsecurity.api.record;

/**
 * DTO for criminal records.
 * <p>
 * Note: Involved investigations are derived from InvestigationManager at runtime,
 * not stored in this DTO.
 */
public interface CriminalRecordDto extends PlayerRecordDto {

    /**
     * Gets the current wanted level.
     *
     * @return the wanted level (0 or higher)
     */
    int wantedLevel();
}

