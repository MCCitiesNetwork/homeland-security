package com.minecraftcitiesnetwork.homelandsecurity.api.npc;

import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

public interface EntityNPC<EntityType extends Entity> extends NPC {

    @NotNull EntityType entity();

}

