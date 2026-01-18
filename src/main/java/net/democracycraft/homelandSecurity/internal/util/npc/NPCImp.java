package net.democracycraft.homelandSecurity.internal.util.npc;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;

public abstract class NPCImp implements NPC {

    protected final HomelandSecurity plugin;

    protected NPCImp(HomelandSecurity plugin) {
        this.plugin = plugin;
    }
}

