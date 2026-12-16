package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.Skins;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * One row of {@code PlayerCorpseClue}: the body of a player, one per case.
 * <p>
 * {@code ownerEntityUniqueIdentifier} is the player who died. The skin is the one they wore, null
 * for a corpse saved before skins were kept or for a player whose profile had none.
 */
public record PlayerCorpseClueEntity(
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
        @Nullable String skinValue,
        @Nullable String skinSignature
) {

    /** The row of a player's corpse: its shared columns, who died and when, and their skin. Saved without a facing. */
    public static @NotNull PlayerCorpseClueEntity of(@NotNull ClueColumns clue, @Nullable UUID ownerEntityUniqueIdentifier,
                                                  long timeOfDeathEpochMs, @Nullable String skinValue,
                                                  @Nullable String skinSignature) {
        return new PlayerCorpseClueEntity(clue.keyName(), clue.namespace(), clue.name(), clue.description(), clue.investigationUuid(),
                clue.clueUniqueIdentifier(), clue.clueType(), clue.worldUniqueIdentifier(), clue.clueXLocation(),
                clue.clueYLocation(), clue.clueZLocation(), 0.0f, 0.0f,
                ownerEntityUniqueIdentifier, timeOfDeathEpochMs, skinValue, skinSignature);
    }

    /** The skin the stored columns hold, empty for a corpse saved without one. */
    public @NotNull Optional<ProfileProperty> skin() {
        if (skinValue == null) {
            return Optional.empty();
        }
        return skinSignature == null ? Skins.of(skinValue) : Skins.of(skinValue, skinSignature);
    }

    /** The columns this row shares with every clue table. */
    public @NotNull ClueColumns clue() {
        return new ClueColumns(keyName, namespace, name, description, investigationUuid, clueUniqueIdentifier,
                clueType, worldUniqueIdentifier, clueXLocation, clueYLocation, clueZLocation);
    }
}
