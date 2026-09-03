package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface EntityCorpse<EntityCorpseDataType extends EntityCorpseDto> extends Corpse<EntityCorpseDataType> {

    @NotNull EntityType getEntityType();

    @NotNull UUID getEntityUniqueIdentifier();

    /**
     * The corpse's NPC, created on first use. Creating the NPC is a world act - it registers with
     * the NPC manager, and entity corpses spawn a real entity - so only spawn paths should call
     * this while the body is absent. Passive readers use {@link #getSpawnedNPC()}.
     */
    @NotNull NPC getNPC();

    /**
     * The NPC if it has ever been built, without building it. This is how listeners and menus look
     * at the body of a case whose scene may be inactive: a corpse with no NPC has no body in the
     * world, and reading it must not put one there.
     *
     * @return the NPC, or null while the body has never been spawned
     */
    @Nullable NPC getSpawnedNPC();
}
