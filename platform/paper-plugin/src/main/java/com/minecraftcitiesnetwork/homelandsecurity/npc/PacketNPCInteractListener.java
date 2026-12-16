package com.minecraftcitiesnetwork.homelandsecurity.npc;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.HomelandSecurityNPCInteractEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.PacketNPC;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public final class PacketNPCInteractListener extends PacketListenerAbstract {

    private final @NotNull Plugin api;
    private final @NotNull Supplier<NPCManager> npcManager;

    public PacketNPCInteractListener(@NotNull Plugin api, @NotNull Supplier<NPCManager> npcManager) {
        this.api = api;
        this.npcManager = npcManager;
    }

    @Override
    public void onPacketReceive(@NotNull PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);

            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.INTERACT_AT) {
                return;
            }

            if (event.getPlayer() instanceof Player player) {
                int entityId = wrapper.getEntityId();
                Optional<PacketNPC> found = npcManager.get().getPacketNPCByEntityId(entityId);

                if (found.isPresent()) {
                    PacketNPC packetNPC = found.orElseThrow();
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            new HomelandSecurityNPCInteractEvent(
                                    player,
                                    packetNPC
                            ).callEvent();
                        }
                    }.runTask(api);
                }
            }
        }
    }
}