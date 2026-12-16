package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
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
public class RecordedHazardAttack extends RecordedAttackerAttack implements HazardAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull Hazard hazard;
    private final byte @NotNull [] causeBytes;

    public RecordedHazardAttack(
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

    public RecordedHazardAttack(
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
    public @NotNull Hazard hazard() {
        return hazard;
    }

    @Override
    public byte @NotNull [] causeBytes() {
        return causeBytes.clone();
    }
}
