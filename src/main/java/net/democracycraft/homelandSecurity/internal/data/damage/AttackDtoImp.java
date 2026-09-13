package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Base implementation for {@link AttackDto} providing common fields and behavior.
 * <p>
 * Immutable but for one field: whether this hit was the one the victim died to. Nothing at the
 * moment of the hit can answer that - the event has not finished resolving, and a totem or a later
 * handler can still save them - so the death sets it afterwards through {@link #markLethal()}.
 * Subtypes add specific metadata (e.g., weapon, projectile).
 */
public abstract class AttackDtoImp implements AttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID uniqueIdentifier;
    private final TimestampDto timestamp;
    private final UUID victimUniqueIdentifier;
    private final LocationDto location;
    private final boolean wasHit;
    private final double damage;
    /** Set when the victim actually dies, by {@code KillingBlows}, and never at damage time. */
    private boolean wasLethal;

    protected AttackDtoImp(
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

    /**
     * Records that this hit is the one the victim died to.
     * <p>
     * The one thing about an attack that its own damage event cannot answer, which is why this is a
     * setter on an otherwise immutable object rather than a constructor argument. Called from the
     * death and nowhere else - see {@code KillingBlows} for why.
     */
    public void markLethal() {
        this.wasLethal = true;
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
