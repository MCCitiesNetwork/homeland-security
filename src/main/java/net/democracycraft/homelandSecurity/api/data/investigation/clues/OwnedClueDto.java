package net.democracycraft.homelandSecurity.api.data.investigation.clues;

import java.util.UUID;

/**
 * DTO for a clue that is associated with an owning entity.
 */
public interface OwnedClueDto extends ClueDto {

    UUID clueOwnerUniqueIdentifier();
}

