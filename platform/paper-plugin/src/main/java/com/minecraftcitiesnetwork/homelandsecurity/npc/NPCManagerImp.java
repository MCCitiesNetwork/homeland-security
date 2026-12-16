package com.minecraftcitiesnetwork.homelandsecurity.npc;

import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.PacketNPC;
import com.minecraftcitiesnetwork.homelandsecurity.util.ClassHierarchy;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Default {@link NPCManager} implementation.
 * <p>
 * This manager stores NPCs by type in a map keyed by {@code Class<? extends NPC>}.
 * When a NPC is added, it is registered not only under its concrete class but also under:
 * <ul>
 *     <li>all superclasses up the hierarchy (until {@link NPC}), and</li>
 *     <li>all implemented interfaces that extend {@link NPC} (recursively).</li>
 * </ul>
 * This enables queries like "give me all NPCs that implement X" or "all NPCs of base type Y".
 * <p>
 * Concurrency notes:
 * <ul>
 *     <li>The top-level map is a {@link ConcurrentHashMap}.</li>
 *     <li>Each per-type list is a {@link Collections#synchronizedList(List)}.</li>
 *     <li>{@link #getNPCsByType(Class)} returns the <em>live backing collection</em> for that type.
 *     External modifications to the returned collection will affect the manager.</li>
 * </ul>
 */
public class NPCManagerImp implements NPCManager {

    private final @NotNull Map<Class<? extends NPC>, List<NPC>> npcsByType = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, NPC> byId = new ConcurrentHashMap<>();
    private final @NotNull Map<Integer, PacketNPC> packetNPCByEntityId = new ConcurrentHashMap<>();

    /**
     * Creates an empty NPC manager.
     */
    public NPCManagerImp() {}

    /**
     * Retrieves all unique NPCs registered in the manager.
     * <p>
     * Because each NPC is stored under multiple keys (class, superclasses, interfaces), this method
     * deduplicates the result by collecting into a {@link java.util.Set}.
     *
     * @return a snapshot containing all unique NPCs currently registered.
     */
    @Override
    public @NotNull Collection<NPC> allNPCs() {
        return npcsByType.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toSet());
    }

    /**
     * Returns the live collection of NPCs registered under the given type.
     * <p>
     * If no collection exists for the given type yet, it is created.
     *
     * @param npcClass the class or interface to filter by.
     * @param <NPCType> the NPC subtype.
     * @return a live, synchronized list containing the NPCs registered for {@code npcClass}.
     */
    @Override
    @SuppressWarnings("unchecked")
    public <NPCType extends NPC> @NotNull Collection<NPCType> getNPCsByType(@NotNull Class<NPCType> npcClass) {
        return (Collection<NPCType>) npcsByType.computeIfAbsent(
                npcClass,
                _ -> Collections.synchronizedList(new ArrayList<>())
        );
    }

    /**
     * Retrieves a NPC by its unique identifier.
     *
     * @param npcUniqueIdentifier the NPC unique identifier.
     * @return the NPC, or empty when there is none.
     */
    @Override
    public @NotNull Optional<NPC> getNPCById(@NotNull UUID npcUniqueIdentifier) {
        return Optional.ofNullable(byId.get(npcUniqueIdentifier));
    }

    /**
     * Registers a NPC in the manager.
     * <p>
     * The NPC will be registered under all related "NPC types" of {@code npc.getClass()}, i.e.
     * its concrete class, its superclasses (up to {@link NPC}), and any interfaces in its hierarchy
     * that extend {@link NPC}.
     *
     * @param npc the NPC instance to register. If {@code null}, the call is ignored.
     */
    @Override
    public void addNPC(@NotNull NPC npc) {

        UUID id = npc.uniqueIdentifier();
        if (id != null) {
            byId.put(id, npc);
        }

        Set<Class<? extends NPC>> types = ClassHierarchy.<NPC>within(NPC.class, npc.getClass());

        for (Class<? extends NPC> type : types) {
            addNPCToInternalMap(type, npc);
        }

        if(npc instanceof PacketNPC packetNPC) {
            packetNPCByEntityId.put(packetNPC.entityId(), packetNPC);
        }
    }

    /**
     * Adds a NPC instance to the per-type backing list.
     */
    @SuppressWarnings("unchecked")
    private <NPCType extends NPC> void addNPCToInternalMap(@NotNull Class<? extends NPC> type, @NotNull NPC npc) {
        Class<NPCType> targetClass = (Class<NPCType>) type;
        NPCType targetNPC = (NPCType) npc;

        getNPCsByType(targetClass).add(targetNPC);
    }

    /**
     * Unregisters a NPC from the manager.
     * <p>
     * Removes the NPC from all type registrations created during {@link #addNPC(NPC)}.
     * If, after removal, a per-type list becomes empty it is removed from the internal map.
     *
     * @param npc the NPC instance to unregister.
     */
    @Override
    public void removeNPC(@NotNull NPC npc) {

        UUID id = npc.uniqueIdentifier();
        if (id != null) {
            byId.remove(id, npc);
        }

        Set<Class<? extends NPC>> types = ClassHierarchy.<NPC>within(NPC.class, npc.getClass());

        for (Class<? extends NPC> type : types) {
            List<NPC> list = npcsByType.get(type);
            if (list != null) {
                list.remove(npc);
                if (list.isEmpty()) {
                    npcsByType.remove(type);
                }
            }
        }

        if (npc instanceof PacketNPC packetNPC) {
            packetNPCByEntityId.remove(packetNPC.entityId(), packetNPC);
        }
    }

    @Override
    public @NotNull Optional<PacketNPC> getPacketNPCByEntityId(int entityId) {
        return Optional.ofNullable(packetNPCByEntityId.get(entityId));
    }
}

