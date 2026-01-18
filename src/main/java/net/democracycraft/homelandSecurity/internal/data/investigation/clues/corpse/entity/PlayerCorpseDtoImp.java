package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class PlayerCorpseDtoImp extends EntityCorpseDtoImp implements PlayerCorpseDto {

    public PlayerCorpseDtoImp(UUID investigationUniqueIdentifier, UUID corpseId, TimestampDto timeOfDeath, LocationDto location, UUID entityUniqueIdentifier) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier);
    }

    public PlayerCorpseDtoImp(UUID investigationUniqueIdentifier, @NotNull Player player, TimestampDto timeOfDeath, LocationDto location, UUID corpseId) {
        super(corpseId, player.getUniqueId(),  timeOfDeath, location, "PLAYER", investigationUniqueIdentifier);
    }

}
