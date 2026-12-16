package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public interface EntityCorpse<EntityCorpseDataType extends EntityCorpseDto> extends Corpse<EntityCorpseDataType> {

    @NotNull EntityType entityType();

    @NotNull UUID entityUniqueIdentifier();

    /**
     * The corpse's NPC, created on first use. Creating the NPC is a world act - it registers with
     * the NPC manager, and entity corpses spawn a real entity - so only spawn paths should call
     * this while the body is absent. Passive readers use {@link #spawnedNPC()}.
     */
    @NotNull NPC npc();

    /**
     * The NPC if it has ever been built, without building it. This is how listeners and menus look
     * at the body of a case whose scene may be inactive: a corpse with no NPC has no body in the
     * world, and reading it must not put one there.
     *
     * @return the NPC, or empty while the body has never been spawned
     */
    @NotNull Optional<NPC> spawnedNPC();

    /**
     * Whether {@code candidate} is this corpse's NPC, the same object and not an equal one, without
     * building the NPC when it has never been built.
     */
    boolean isSpawnedAs(@NotNull NPC candidate);
}
