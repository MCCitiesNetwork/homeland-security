package net.democracycraft.homelandSecurity.internal.util.npc;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Sends one packet to many viewers. Everything a replay renders goes to the viewers of that
 * replay and nobody else, which without this helper is the same send loop copy-pasted at every
 * call site.
 */
public final class PacketFanout {

    private PacketFanout() {
    }

    /**
     * Sends the wrapper to every viewer in turn. An empty collection is a no-op.
     *
     * @param packetEvents the PacketEvents API doing the sending
     * @param viewers the players to receive the packet
     * @param wrapper the packet to send
     */
    public static void send(
            @NotNull PacketEventsAPI<?> packetEvents,
            @NotNull Collection<Player> viewers,
            @NotNull PacketWrapper<?> wrapper
    ) {
        for (Player viewer : viewers) {
            packetEvents.getPlayerManager().sendPacket(viewer, wrapper);
        }
    }
}
