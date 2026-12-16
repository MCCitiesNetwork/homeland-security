package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/** A driven clue as it is stored: the item it is, and what leaves it at a scene. */
public interface DrivenItemClueDto extends DrivenItemDto {

    /** The materials of the weapons that leave this clue. */
    @NotNull List<String> triggerMaterials();

    /** The attack type that leaves this clue, as its name. */
    @NotNull String triggerAttackType();

    /** The clue this record describes. */
    @NotNull DrivenItemClue toDrivenItemClue();
}
