package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code tameable_corpse_clues}: the body of a pet, one per case.
 */
public record TameableCorpseClueRow(
        @NotNull String keyName,
        @NotNull String namespace,
        @NotNull String name,
        @NotNull String description,
        @NotNull UUID investigationUuid,
        @NotNull UUID clueUniqueIdentifier,
        @NotNull String clueType,
        @NotNull UUID worldUniqueIdentifier,
        double clueXLocation,
        double clueYLocation,
        double clueZLocation,
        float clueYaw,
        float cluePitch,
        @Nullable UUID ownerEntityUniqueIdentifier,
        long timeOfDeathEpochMs,
        @NotNull UUID entityUuid,
        @NotNull String entityType,
        @NotNull UUID tameableOwnerUuid,
        @NotNull String petSerializedComponentName,
        @NotNull String collarColor
) {

    /** The row of a pet's corpse: its shared columns, and the pet. Saved without a facing. */
    public static @NotNull TameableCorpseClueRow of(@NotNull ClueColumns clue, @Nullable UUID ownerEntityUniqueIdentifier,
                                                    long timeOfDeathEpochMs, @NotNull UUID entityUuid,
                                                    @NotNull String entityType, @NotNull UUID tameableOwnerUuid,
                                                    @NotNull String petSerializedComponentName,
                                                    @NotNull String collarColor) {
        return new TameableCorpseClueRow(clue.keyName(), clue.namespace(), clue.name(), clue.description(), clue.investigationUuid(),
                clue.clueUniqueIdentifier(), clue.clueType(), clue.worldUniqueIdentifier(), clue.clueXLocation(),
                clue.clueYLocation(), clue.clueZLocation(), 0.0f, 0.0f,
                ownerEntityUniqueIdentifier, timeOfDeathEpochMs, entityUuid, entityType, tameableOwnerUuid,
                petSerializedComponentName, collarColor);
    }

    /** The columns this row shares with every clue table. */
    public @NotNull ClueColumns clue() {
        return new ClueColumns(keyName, namespace, name, description, investigationUuid, clueUniqueIdentifier,
                clueType, worldUniqueIdentifier, clueXLocation, clueYLocation, clueZLocation);
    }
}
