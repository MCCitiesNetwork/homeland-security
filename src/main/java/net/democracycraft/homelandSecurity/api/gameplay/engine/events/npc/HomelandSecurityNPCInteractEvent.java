package net.democracycraft.homelandSecurity.api.gameplay.engine.events.npc;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public class HomelandSecurityNPCInteractEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final NPC npc;

    public HomelandSecurityNPCInteractEvent(Player player, NPC npc) {
        super(player);
        this.npc = npc;
    }

    public NPC getNPC() {
        return npc;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
