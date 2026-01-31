package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface EntityCorpse<EntityCorpseDataType extends EntityCorpseDto> extends Corpse<EntityCorpseDataType> {

    @NotNull EntityType getEntityType();

    @NotNull UUID getEntityUniqueIdentifier();

    @NotNull NPC getNPC();
}
