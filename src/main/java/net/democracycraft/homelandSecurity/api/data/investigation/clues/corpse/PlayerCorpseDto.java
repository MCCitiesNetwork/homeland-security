package net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse;

import com.destroystokyo.paper.profile.ProfileProperty;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity.PlayerCorpseDtoImp;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface PlayerCorpseDto extends EntityCorpseDto {

    /**
     * The skin the player died in, kept so the body wears it after a restart without a lookup.
     *
     * @return the {@code textures} property, or null when none was captured
     */
    @Nullable ProfileProperty skin();

    @NotNull
    @Contract("_, _, _, _, _ -> new")
    static PlayerCorpseDto of(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location
    ) {
        return new PlayerCorpseDtoImp(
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
        return of(investigationUniqueIdentifier, entityUniqueIdentifier, corpseUniqueIdentifier,
                timeOfDeath, location, playerName, null);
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
            @Nullable ProfileProperty skin
    ) {
        return new PlayerCorpseDtoImp(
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
                player.getName(), null);
    }
}
