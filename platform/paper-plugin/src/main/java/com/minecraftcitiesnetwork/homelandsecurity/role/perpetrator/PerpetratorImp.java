package com.minecraftcitiesnetwork.homelandsecurity.role.perpetrator;

import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.Perpetrator;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Base implementation for {@link Perpetrator}.
 */
public abstract class PerpetratorImp implements Perpetrator {

    private final @NotNull UUID uniqueIdentifier;
    private final @NotNull Location locationAtCrime;

    protected PerpetratorImp(@NotNull UUID uniqueIdentifier, @NotNull Location locationAtCrime) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.locationAtCrime = Objects.requireNonNull(locationAtCrime, "locationAtCrime");
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull Location locationAtCrime() {
        return locationAtCrime;
    }

}
