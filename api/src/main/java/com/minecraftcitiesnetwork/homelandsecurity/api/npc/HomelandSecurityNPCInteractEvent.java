package com.minecraftcitiesnetwork.homelandsecurity.api.npc;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public class HomelandSecurityNPCInteractEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull NPC npc;

    public HomelandSecurityNPCInteractEvent(@NotNull Player player, @NotNull NPC npc) {
        super(player);
        this.npc = npc;
    }

    public @NotNull NPC npc() {
        return npc;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
