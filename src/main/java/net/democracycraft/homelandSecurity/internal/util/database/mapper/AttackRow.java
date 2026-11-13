package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code attacks}: every kind of hit in one shape, told apart by {@code damageType}.
 * The nullable columns belong to the kinds that have them.
 * <p>
 * {@code world} is the world's UUID, in a {@code VARCHAR(64)} where the other tables use 36.
 */
public record AttackRow(
        @NotNull UUID uniqueIdentifier,
        @NotNull UUID investigationUuid,
        @NotNull String damageType,
        long timestampEpochMs,
        @NotNull UUID victimUuid,
        @NotNull UUID world,
        double attackXLocation,
        double attackYLocation,
        double attackZLocation,
        boolean wasHit,
        double damage,
        boolean wasLethal,
        @Nullable UUID attackerUuid,
        @Nullable String damagerEntityType,
        byte @Nullable [] weaponBytes,
        byte @Nullable [] projectileBytes,
        @Nullable Double distance,
        @Nullable Double yaw,
        @Nullable Double pitch
) {
}
