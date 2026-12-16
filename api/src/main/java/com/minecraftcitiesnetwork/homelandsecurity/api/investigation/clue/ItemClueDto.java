package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import org.jetbrains.annotations.NotNull;

/**
 * DTO for an item-backed clue.
 */
public interface ItemClueDto extends OwnedClueDto {

    /** Serialized ItemStack bytes. */
    byte @NotNull [] itemBytes();


}

