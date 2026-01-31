package net.democracycraft.homelandSecurity.api.data.investigation.clues;

import org.jetbrains.annotations.NotNull;

/**
 * DTO for an item-backed clue.
 */
public interface ItemClueDto extends OwnedClueDto {

    /** Serialized ItemStack bytes. */
    byte @NotNull [] itemBytes();


}

