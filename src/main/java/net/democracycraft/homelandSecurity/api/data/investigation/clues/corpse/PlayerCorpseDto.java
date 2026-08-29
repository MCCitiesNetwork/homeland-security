package net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity.PlayerCorpseDtoImp;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface PlayerCorpseDto extends EntityCorpseDto {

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
        return new PlayerCorpseDtoImp(
                investigationUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                entityUniqueIdentifier,
                playerName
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
        return new PlayerCorpseDtoImp(investigationUniqueIdentifier, player, timeOfDeath, location, corpseId);
    }
}
