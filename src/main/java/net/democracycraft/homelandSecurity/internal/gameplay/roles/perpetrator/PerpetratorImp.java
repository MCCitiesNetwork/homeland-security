package net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator;

import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Base implementation for {@link Perpetrator}.
 */
public abstract class PerpetratorImp implements Perpetrator {

    private final UUID uniqueIdentifier;
    private final Location locationAtCrime;

    protected PerpetratorImp(@NotNull UUID uniqueIdentifier, @NotNull Location locationAtCrime) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.locationAtCrime = Objects.requireNonNull(locationAtCrime, "locationAtCrime");
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull Location getLocationAtCrime() {
        return locationAtCrime;
    }

}
