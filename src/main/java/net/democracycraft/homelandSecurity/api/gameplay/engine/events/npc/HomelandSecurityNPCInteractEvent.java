package net.democracycraft.homelandSecurity.api.gameplay.engine.events.npc;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.entity.Player;

public class HomelandSecurityNPCInteractEvent extends HomelandSecurityPlayerEvent {

    private final NPC npc;

    public HomelandSecurityNPCInteractEvent(Player player, NPC npc) {
        super(player);
        this.npc = npc;
    }

    public NPC getNPC() {
        return npc;
    }
}
