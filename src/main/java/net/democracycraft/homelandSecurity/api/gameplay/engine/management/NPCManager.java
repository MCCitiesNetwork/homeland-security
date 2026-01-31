package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.entity.Interaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;

public interface NPCManager {

    @NotNull Collection<NPC> getAllNPCs();

    <NPCType extends NPC> Collection<NPCType> getNPCsByType(@NotNull Class<NPCType> npcClass);

    @Nullable NPC getNPCById(@NotNull UUID npcUniqueIdentifier);

    void addNPC(@NotNull NPC npc);

    void removeNPC(@NotNull NPC npc);

    @Nullable PacketNPC getPacketNPCByEntityId(int entityId);

}
