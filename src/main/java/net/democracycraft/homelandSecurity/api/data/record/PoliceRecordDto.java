package net.democracycraft.homelandSecurity.api.data.record;

/**
 * DTO for police records.
 * <p>
 * Note: Completed investigations are derived from InvestigationManager at runtime,
 * not stored in this DTO.
 */
public interface PoliceRecordDto extends PlayerRecordDto {
    // No additional fields - investigations are derived from InvestigationManager
}

