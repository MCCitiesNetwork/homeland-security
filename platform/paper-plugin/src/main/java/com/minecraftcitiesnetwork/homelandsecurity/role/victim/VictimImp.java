package com.minecraftcitiesnetwork.homelandsecurity.role.victim;

import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.Victim;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Base implementation for {@link Victim}.
 */
public abstract class VictimImp implements Victim {

    private final @NotNull UUID uniqueIdentifier;
    private final @NotNull Location locationAtCrime;

    protected VictimImp(@NotNull UUID uniqueIdentifier, @NotNull Location locationAtCrime) {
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
