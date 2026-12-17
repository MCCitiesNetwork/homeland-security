package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * One row of {@code Attack}: every kind of hit in one shape, told apart by {@code damageType}.
 * The nullable columns belong to the kinds that have them.
 * <p>
 * {@code world} is the world's UUID, in a {@code VARCHAR(64)} where the other tables use 36.
 * <p>
 * {@code dealtOrder} is where the hit came in its fight. A time is stored to the second, and most
 * fights have several hits in one, so the time alone cannot say who struck first. Null on a row
 * written before the column existed.
 * <p>
 * {@code answeringAttackerUuid}, {@code answeringVictimUuid} and {@code lawfulness} are what a hit could
 * only say as it landed: who answers for it (null for nobody), who it was on, and why it was no crime
 * there and then, or that it was one: a {@code Lawfulness} by name, {@code UNKNOWN} on a lawful row
 * written before the reason was kept (V13). A row written before they were kept has all three null, and
 * {@code answeringVictimUuid} is never null on one written since, which is how the two are told apart.
 * <p>
 * {@code attackerLife} is which life of whoever answers for the hit its harm was begun in, and
 * {@code victimSideLife} which life of whoever's side it is on it lands on. Both are null on a row
 * written before they were kept.
 */
public record AttackEntity(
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
        @Nullable Double pitch,
        @Nullable Integer dealtOrder,
        @Nullable UUID answeringAttackerUuid,
        @Nullable UUID answeringVictimUuid,
        @Nullable String lawfulness,
        @Nullable Integer attackerLife,
        @Nullable Integer victimSideLife
) {

    /**
     * The hazard a hazard row names in {@code damagerEntityType}, or {@link Hazard#UNKNOWN} when the
     * column is empty or names one this version does not know.
     */
    public @NotNull Hazard storedHazard() {
        return damagerEntityType == null ? Hazard.UNKNOWN : Hazard.ofStored(damagerEntityType);
    }

    /**
     * Which life of each side the hit is of, or empty when that was never kept. Both are read or
     * neither: a row holding only one of the two, or one that cannot be a life - below zero - is read
     * as never kept, as a step-in notice's row is. It costs only its own row, and the load counts such
     * rows ({@link #hasUnreadableLives}).
     */
    public @NotNull OptionalInt storedAttackerLife() {
        return hasUnreadableLives() ? OptionalInt.empty() : readable(attackerLife);
    }

    /** As {@link #storedAttackerLife}, for the side the hit is on. */
    public @NotNull OptionalInt storedVictimSideLife() {
        return hasUnreadableLives() ? OptionalInt.empty() : readable(victimSideLife);
    }

    /** Whether the row holds only one of its two lives, or on either side a life that cannot be one. */
    public boolean hasUnreadableLives() {
        return (attackerLife == null) != (victimSideLife == null) || isBelowZero(attackerLife) || isBelowZero(victimSideLife);
    }

    private static @NotNull OptionalInt readable(@Nullable Integer life) {
        return life == null || life < 0 ? OptionalInt.empty() : OptionalInt.of(life);
    }

    private static boolean isBelowZero(@Nullable Integer life) {
        return life != null && life < 0;
    }

    /** This row under another id, for a copy of the hit that is stored on its own. */
    public @NotNull AttackEntity withUniqueIdentifier(@NotNull UUID id) {
        return new AttackEntity(id, investigationUuid, damageType, timestampEpochMs, victimUuid, world,
                attackXLocation, attackYLocation, attackZLocation, wasHit, damage, wasLethal, attackerUuid,
                damagerEntityType, weaponBytes, projectileBytes, distance, yaw, pitch, dealtOrder,
                answeringAttackerUuid, answeringVictimUuid, lawfulness, attackerLife, victimSideLife);
    }
}
