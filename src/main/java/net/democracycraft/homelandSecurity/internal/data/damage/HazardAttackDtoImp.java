package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Implementation of {@link HazardAttackDto}. Always a hit: a hazard that did no damage is not
 * recorded at all.
 * <p>
 * The entity type an attacker attack carries is the hazard's name here, which is what lets the
 * attack table store it in the column it already has.
 */
public class HazardAttackDtoImp extends AttackerAttackDtoImp implements HazardAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Hazard hazard;
    private final byte[] causeBytes;

    public HazardAttackDtoImp(
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            double damage,
            boolean wasLethal,
            @NotNull Hazard hazard,
            byte @NotNull [] causeBytes
    ) {
        super(
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                true,
                damage,
                wasLethal,
                Objects.requireNonNull(hazard, "hazard").name()
        );
        this.hazard = hazard;
        this.causeBytes = causeBytes.clone();
    }

    public HazardAttackDtoImp(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            double damage,
            boolean wasLethal,
            @NotNull Hazard hazard,
            byte @NotNull [] causeBytes
    ) {
        super(
                attackUniqueIdentifier,
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                true,
                damage,
                wasLethal,
                Objects.requireNonNull(hazard, "hazard").name()
        );
        this.hazard = hazard;
        this.causeBytes = causeBytes.clone();
    }

    @Override
    public @NotNull Hazard getHazard() {
        return hazard;
    }

    @Override
    public byte @NotNull [] getCauseBytes() {
        return causeBytes.clone();
    }
}
