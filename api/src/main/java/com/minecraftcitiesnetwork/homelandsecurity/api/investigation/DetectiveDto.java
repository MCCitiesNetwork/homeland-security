package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * DTO representing a detective assignment to an investigation.
 * <p>
 * Contains the detective's unique identifier and their progress on the investigation.
 */
public interface DetectiveDto extends Dto {

    /**
     * Gets the unique identifier of the detective.
     *
     * @return the detective's UUID
     */
    @NotNull UUID detectiveUniqueIdentifier();

    /**
     * Gets the detective's progress on the investigation.
     *
     * @return the progress value
     */
    int progress();
}
