package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for detective assignments.
 */
public record DetectiveDtoImp(
        @NotNull UUID detectiveUniqueIdentifier,
        int progress
) implements DetectiveDto {

    public DetectiveDtoImp(
            @NotNull UUID detectiveUniqueIdentifier,
            int progress
    ) {
        this.detectiveUniqueIdentifier = Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        this.progress = progress;
    }

}
