package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.npc.HomelandSecurityNPCInteractEvent;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public class PacketNPCInteractListener extends PacketListenerAbstract {

    private final @NotNull HomelandSecurity api;

    public PacketNPCInteractListener(@NotNull HomelandSecurity api) {
        this.api = api;
    }

    @Override
    public void onPacketReceive(@NonNull PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);

            // api.getLogger().info("Received INTERACT_ENTITY packet: EntityID=" + wrapper.getEntityId() + ", Action=" + wrapper.getAction());

            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.INTERACT_AT) {
                return;
            }

            if (event.getPlayer() instanceof Player player) {
                int entityId = wrapper.getEntityId();
                PacketNPC packetNPC = api.getNPCManager().getPacketNPCByEntityId(entityId);

                if (packetNPC != null) {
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