package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public interface PlayerCorpseDto extends EntityCorpseDto {

    /**
     * The skin the player died in, kept so the body wears it after a restart without a lookup.
     *
     * @return the {@code textures} property, or empty when none was captured
     */
    @NotNull Optional<ProfileProperty> skin();

    @NotNull
    @Contract("_, _, _, _, _ -> new")
    static PlayerCorpseDto of(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location
    ) {
        return new RecordedPlayerCorpse(
                investigationUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                entityUniqueIdentifier
        );
    }

    @NotNull
    @Contract("_, _, _, _, _, _ -> new")
    static PlayerCorpseDto of(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull String playerName
    ) {
        return new RecordedPlayerCorpse(
                investigationUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                entityUniqueIdentifier,
                playerName
        );
    }

    @NotNull
    @Contract("_, _, _, _, _, _, _ -> new")
    static PlayerCorpseDto of(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull String playerName,
            @NotNull ProfileProperty skin
    ) {
        return new RecordedPlayerCorpse(
                investigationUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                entityUniqueIdentifier,
                playerName,
                skin
        );
    }

    @NotNull
    @Contract("_, _, _, _, _ -> new")
    static PlayerCorpseDto of(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Player player,
            @NotNull UUID corpseId,
            @NotNull LocationDto location,
            @NotNull TimestampDto timeOfDeath
    ) {
        return of(investigationUniqueIdentifier, player.getUniqueId(), corpseId, timeOfDeath, location,
                player.getName());
    }
}
