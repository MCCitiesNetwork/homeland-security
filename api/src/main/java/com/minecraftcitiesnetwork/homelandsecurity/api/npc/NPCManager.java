package com.minecraftcitiesnetwork.homelandsecurity.api.npc;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface NPCManager {

    @NotNull Collection<NPC> allNPCs();

    <NPCType extends NPC> @NotNull Collection<NPCType> getNPCsByType(@NotNull Class<NPCType> npcClass);

    @NotNull Optional<NPC> getNPCById(@NotNull UUID npcUniqueIdentifier);

    void addNPC(@NotNull NPC npc);

    void removeNPC(@NotNull NPC npc);

    @NotNull Optional<PacketNPC> getPacketNPCByEntityId(int entityId);

}
