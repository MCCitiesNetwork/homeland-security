package net.democracycraft.homelandSecurity.internal.data.investigation;

import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for detective assignments.
 */
public record DetectiveDtoImp(
        UUID detectiveUniqueIdentifier,
        int progress
) implements DetectiveDto {

    public DetectiveDtoImp(
            @NotNull UUID detectiveUniqueIdentifier,
            int progress
    ) {
        this.detectiveUniqueIdentifier = Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
        this.progress = progress;
    }

    @Override
    public @NotNull UUID detectiveUniqueIdentifier() {
        return detectiveUniqueIdentifier;
    }

    @Override
    public int progress() {
        return progress;
    }
}
