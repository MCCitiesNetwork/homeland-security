package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.entity.Interaction;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

public interface NPCManager {

    Collection<NPC> getAllNPCs();

    <NPCType extends NPC> Collection<NPCType> getNPCsByType(@NotNull Class<NPCType> npcClass);

    NPC getNPCById(@NotNull UUID npcUniqueIdentifier);

    void addNPC(@NotNull NPC npc);

    void removeNPC(@NotNull NPC npc);

    PacketNPC getPacketNPCByEntityId(int entityId);

}
