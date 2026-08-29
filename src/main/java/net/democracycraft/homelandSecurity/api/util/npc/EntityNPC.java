package net.democracycraft.homelandSecurity.api.util.npc;

import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

public interface EntityNPC<EntityType extends Entity> extends NPC {

    @NotNull EntityType getEntity();

}

