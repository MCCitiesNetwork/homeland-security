package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.DescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.Skins;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Serial;
import java.util.Optional;
import java.util.UUID;

public class RecordedPlayerCorpse extends RecordedEntityCorpse implements PlayerCorpseDto {

    @Serial
    private static final long serialVersionUID = 1L;

    // Kept as strings: ProfileProperty is not serializable.
    private final @Nullable String skinValue;
    private final @Nullable String skinSignature;

    public RecordedPlayerCorpse(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseId,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier
    ) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier);
        this.skinValue = null;
        this.skinSignature = null;
    }

    /** A corpse with a name and no skin recorded. */
    public RecordedPlayerCorpse(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseId,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull String playerName
    ) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier, createPlayerKeyedDescribable(playerName));
        this.skinValue = null;
        this.skinSignature = null;
    }

    public RecordedPlayerCorpse(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseId,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull String playerName,
            @NotNull ProfileProperty skin
    ) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier, createPlayerKeyedDescribable(playerName));
        this.skinValue = skin.getValue();
        this.skinSignature = skin.getSignature();
    }

    @Override
    public @NotNull Optional<ProfileProperty> skin() {
        if (skinValue == null) {
            return Optional.empty();
        }
        return skinSignature == null ? Skins.of(skinValue) : Skins.of(skinValue, skinSignature);
    }

    private static @NotNull KeyedDescribableDto createPlayerKeyedDescribable(@NotNull String playerName) {
        final String displayName = !playerName.isBlank() ? playerName : "Unknown Player";
        final String keyNamespace = "homelandsecurity";
        final String keyValue = "corpse_player";

        final DescribableDto describable = new DescribableDto(
                displayName,
                "A corpse can be used as a clue."
        );

        return new KeyedDescribableDto(keyNamespace, keyValue, describable);
    }

}
