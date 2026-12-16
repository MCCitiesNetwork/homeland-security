package com.minecraftcitiesnetwork.homelandsecurity.api.record;

/**
 * DTO for police records.
 * <p>
 * Note: Completed investigations are derived from InvestigationManager at runtime,
 * not stored in this DTO.
 */
public interface PoliceRecordDto extends PlayerRecordDto {
    // No additional fields - investigations are derived from InvestigationManager
}

