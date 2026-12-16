package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code ItemClue}: an item left at a scene, and the player it belonged to.
 */
public record ItemClueEntity(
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
        @NotNull UUID ownerUuid,
        byte @NotNull [] itemBytes
) {

    /** The row of an item clue: its shared columns, and the player it belonged to. Saved without a facing. */
    public static @NotNull ItemClueEntity of(@NotNull ClueColumns clue, @NotNull UUID ownerUuid, byte @NotNull [] itemBytes) {
        return new ItemClueEntity(clue.keyName(), clue.namespace(), clue.name(), clue.description(), clue.investigationUuid(),
                clue.clueUniqueIdentifier(), clue.clueType(), clue.worldUniqueIdentifier(), clue.clueXLocation(),
                clue.clueYLocation(), clue.clueZLocation(), 0.0f, 0.0f, ownerUuid, itemBytes);
    }

    /** The columns this row shares with every clue table. */
    public @NotNull ClueColumns clue() {
        return new ClueColumns(keyName, namespace, name, description, investigationUuid, clueUniqueIdentifier,
                clueType, worldUniqueIdentifier, clueXLocation, clueYLocation, clueZLocation);
    }
}
