package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity;

import net.democracycraft.homelandSecurity.api.data.DescribableDto;
import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.internal.data.DescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.KeyedDescribableDtoImp;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class PlayerCorpseDtoImp extends EntityCorpseDtoImp implements PlayerCorpseDto {

    public PlayerCorpseDtoImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseId,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier
    ) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier);
    }

    public PlayerCorpseDtoImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseId,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier,
            @Nullable String playerName
    ) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier, createPlayerKeyedDescribable(playerName));
    }

    public PlayerCorpseDtoImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Player player,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID corpseId
    ) {
        super(corpseId, player.getUniqueId(),  timeOfDeath, location, "PLAYER", investigationUniqueIdentifier, createPlayerKeyedDescribable(player.getName()));
    }

    private static @NotNull KeyedDescribableDto createPlayerKeyedDescribable(@Nullable String playerName) {
        final String displayName = playerName != null && !playerName.isBlank() ? playerName : "Unknown Player";
        final String keyNamespace = "homelandsecurity";
        final String keyValue = "corpse_player";
        
        final DescribableDto describable = new DescribableDtoImp(
                displayName,
                "A corpse can be used as a clue."
        );
        
        return new KeyedDescribableDtoImp(keyNamespace, keyValue, describable);
    }

}
