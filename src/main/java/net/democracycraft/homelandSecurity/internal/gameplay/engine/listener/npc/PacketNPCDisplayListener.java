package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc;

import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.UUID;

public class PacketNPCDisplayListener implements Listener {

    private final HomelandSecurity api;

    public PacketNPCDisplayListener(HomelandSecurity api) {
        this.api = api;
    }


    public void tracker(){
        new BukkitRunnable(){

            @Override
            public void run() {

            }

        }.runTaskTimer(api, 0, 10L);
    }

    @EventHandler
    public void onChunkLoad(@NotNull PlayerChunkLoadEvent event){
        Player player = event.getPlayer();
        long chunkKey = event.getChunk().getChunkKey();

        List<PacketNPC> filteredNPCs = api.getNPCManager().getNPCsByType(PacketNPC.class)
                .stream().filter(npc ->{
                    long npcChunkKey = npc.getLocation().getChunk().getChunkKey();
                    return chunkKey == npcChunkKey;
                }).toList();

        for (PacketNPC filteredNPC : filteredNPCs) {
            if (api.getPerformanceModeManager().shouldHideCorpseFrom(player, filteredNPC)) {
                continue; // performance mode: scene corpses only render from inside the scene
            }
            if (api.isReplayManagerReady() && api.getReplayManager().shouldHideCorpseFromReplayViewer(player, filteredNPC)) {
                continue; // this viewer's replay has not reached the death yet; the corpse must stay hidden
            }
            filteredNPC.spawn(player);
        }
    }

    @EventHandler
    public void onChunkUnload(@NotNull PlayerChunkUnloadEvent event){
        Player player = event.getPlayer();
        long chunkKey = event.getChunk().getChunkKey();

        List<PacketNPC> filteredNPCs = api.getNPCManager().getNPCsByType(PacketNPC.class)
                .stream().filter(npc -> {
                    long npcChunkKey = npc.getLocation().getChunk().getChunkKey();
                    return chunkKey == npcChunkKey;
                }).toList();

        for (PacketNPC filteredNPC : filteredNPCs) {
            filteredNPC.despawn(player);
        }
    }

    @EventHandler
    public void onChangeWorld(@NonNull PlayerChangedWorldEvent changedWorldEvent) {
        Player player = changedWorldEvent.getPlayer();
        UUID fromWorldUUID = changedWorldEvent.getFrom().getUID();
        UUID toWorldUUID = player.getWorld().getUID();


        List<PacketNPC> filteredNPCs = api.getNPCManager().getNPCsByType(PacketNPC.class)
                        .stream().filter(npc ->{
                            UUID npcWorldUUID = npc.getWorld().getUID();
                            return fromWorldUUID.equals(npcWorldUUID) || toWorldUUID.equals(npcWorldUUID);
                }).toList();

        filteredNPCs.forEach(npc -> {
            UUID npcWorldUUID = npc.getWorld().getUID();

            // extra check, but we already know is one of the two

            if(fromWorldUUID.equals(npcWorldUUID)){
                // player left npc world
                npc.despawn(player);
            }
            if(toWorldUUID.equals(npcWorldUUID)){
                // player entered npc world
                if (api.getPerformanceModeManager().shouldHideCorpseFrom(player, npc)) {
                    return; // performance mode: scene corpses only render from inside the scene
                }
                npc.spawn(player);
            }
        });
    }

    @EventHandler
    public void onPlayerJoin(@NonNull PlayerJoinEvent changedWorldEvent) {

        Player player = changedWorldEvent.getPlayer();
        UUID spawnedWorld = player.getWorld().getUID();
        List<PacketNPC> filteredNPCs = api.getNPCManager().getNPCsByType(PacketNPC.class)
                .stream().filter(npc ->{
                    UUID npcWorldUUID = npc.getWorld().getUID();
                    return spawnedWorld.equals(npcWorldUUID);
                }).toList();

        for (PacketNPC filteredNPC : filteredNPCs) {
            long chunkKey = filteredNPC.getLocation().getChunk().getChunkKey();

            if (player.isChunkSent(chunkKey)
                    && !api.getPerformanceModeManager().shouldHideCorpseFrom(player, filteredNPC)){
                filteredNPC.spawn(player);
            }
        }
    }
}
