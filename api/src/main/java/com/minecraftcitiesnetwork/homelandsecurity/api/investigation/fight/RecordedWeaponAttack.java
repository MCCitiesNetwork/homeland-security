package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

/**
 * Immutable implementation of {@link WeaponAttackDto} for melee/weapon hits.
 */
public class RecordedWeaponAttack extends RecordedAttackerAttack implements WeaponAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final byte @NotNull [] weaponBytes;

    public RecordedWeaponAttack(
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            byte @NotNull [] weaponBytes
    ) {
        super(
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                wasHit,
                damage,
                wasLethal,
                "UNKNOWN"
        );
        this.weaponBytes = weaponBytes.clone();
    }

    public RecordedWeaponAttack(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            byte @NotNull [] weaponBytes
    ) {
        super(
                attackUniqueIdentifier,
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                wasHit,
                damage,
                wasLethal,
                "UNKNOWN"
        );
        this.weaponBytes = weaponBytes.clone();
    }

    @Override
    public byte @NotNull [] weaponBytes() {
        return weaponBytes.clone();
    }
}
