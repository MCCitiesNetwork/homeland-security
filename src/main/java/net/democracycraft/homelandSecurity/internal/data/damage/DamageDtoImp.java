package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable base implementation for {@link DamageDto} providing common fields and behavior.
 * Subtypes add specific metadata (e.g., weapon, projectile).
 */
public abstract class DamageDtoImp implements DamageDto {

    private final UUID uniqueIdentifier;
    private final TimestampDto timestamp;
    private final UUID victimUniqueIdentifier;
    private final LocationDto location;
    private final boolean wasHit;
    private final double damage;
    private final boolean wasLethal;

    protected DamageDtoImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal
    ) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp");
        this.victimUniqueIdentifier = Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        this.location = Objects.requireNonNull(location, "location");
        this.wasHit = wasHit;
        this.damage = damage;
        this.wasLethal = wasLethal;
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull TimestampDto getTimestamp() {
        return timestamp;
    }

    @Override
    public @NotNull UUID getVictimUniqueIdentifier() {
        return victimUniqueIdentifier;
    }

    @Override
    public @NotNull LocationDto getLocation() {
        return location;
    }

    @Override
    public boolean wasHit() {
        return wasHit;
    }

    @Override
    public double getDamage() {
        return damage;
    }

    @Override
    public boolean wasLethal() {
        return wasLethal;
    }
}
