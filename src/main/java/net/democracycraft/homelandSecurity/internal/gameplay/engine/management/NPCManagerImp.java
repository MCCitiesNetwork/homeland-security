package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.NPCManager;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.entity.Interaction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;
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

    private final Map<Class<? extends NPC>, List<NPC>> npcsByType = new ConcurrentHashMap<>();
    private final Map<UUID, NPC> byId = new ConcurrentHashMap<>();
    private final Map<Integer, PacketNPC> packetNPCByEntityId = new ConcurrentHashMap<>();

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
    public Collection<NPC> getAllNPCs() {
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
    public <NPCType extends NPC> Collection<NPCType> getNPCsByType(@NonNull Class<NPCType> npcClass) {
        return (Collection<NPCType>) npcsByType.computeIfAbsent(
                npcClass,
                k -> Collections.synchronizedList(new ArrayList<>())
        );
    }

    /**
     * Retrieves a NPC by its unique identifier.
     *
     * @param npcUniqueIdentifier the NPC unique identifier.
     * @return the NPC if present; otherwise {@code null}.
     */
    @Override
    public @Nullable NPC getNPCById(@NonNull UUID npcUniqueIdentifier) {
        return byId.get(npcUniqueIdentifier);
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
    public void addNPC(@NonNull NPC npc) {

        UUID id = npc.getUniqueIdentifier();
        if (id != null) {
            byId.put(id, npc);
        }

        Set<Class<? extends NPC>> types = findAllNPCTypes(npc.getClass());

        for (Class<? extends NPC> type : types) {
            addNPCToInternalMap(type, npc);
        }

        if(npc instanceof PacketNPC packetNPC) {
            packetNPCByEntityId.put(packetNPC.getEntityId(), packetNPC);
        }
    }

    /**
     * Adds a NPC instance to the per-type backing list.
     */
    @SuppressWarnings("unchecked")
    private <NPCType extends NPC> void addNPCToInternalMap(Class<? extends NPC> type, NPC npc) {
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
    public void removeNPC(@NonNull NPC npc) {

        UUID id = npc.getUniqueIdentifier();
        if (id != null) {
            byId.remove(id, npc);
        }

        Set<Class<? extends NPC>> types = findAllNPCTypes(npc.getClass());

        for (Class<? extends NPC> type : types) {
            List<NPC> list = npcsByType.get(type);
            if (list != null) {
                list.remove(npc);
                if (list.isEmpty()) {
                    npcsByType.remove(type);
                }
            }
        }
    }

    @Override
    public PacketNPC getPacketNPCByEntityId(int entityId) {
        return packetNPCByEntityId.get(entityId);
    }

    /**
     * Computes all classes and interfaces in the given type hierarchy that are assignable to
     * {@link NPC}.
     *
     * @param clazz the starting class to analyze.
     * @return a set of all related NPC classes/interfaces for hierarchy registration.
     */
    @SuppressWarnings("unchecked")
    private @NotNull Set<Class<? extends NPC>> findAllNPCTypes(Class<?> clazz) {
        Set<Class<? extends NPC>> types = new HashSet<>();

        while (clazz != null && NPC.class.isAssignableFrom(clazz)) {
            types.add((Class<? extends NPC>) clazz);

            for (Class<?> interfaces : clazz.getInterfaces()) {
                if (NPC.class.isAssignableFrom(interfaces)) {
                    types.add((Class<? extends NPC>) interfaces);
                    types.addAll(findAllNPCTypes(interfaces));
                }
            }
            clazz = clazz.getSuperclass();
        }
        return types;
    }
}

