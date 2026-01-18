package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.corpse.HomelandSecurityCorpseInteractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.npc.HomelandSecurityNPCInteractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

/**
 * Listener responsible for creating corpse interaction events when NPCs match a corpse's NPC.
 */
public class NPCInteractionListener implements Listener {
    private final HomelandSecurity api;

    public NPCInteractionListener(HomelandSecurity api) {
        this.api = api;
    }

    @EventHandler
    public void onInteract(@NonNull HomelandSecurityNPCInteractEvent event) {
        NPC npc = event.getNPC();
        Player player = event.getPlayer();

        Optional<MurderInvestigation> optionalMurderInvestigation = api.getInvestigationManager().getInvestigationsByType(MurderInvestigation.class).stream().filter(murderInvestigation -> {
            Corpse<?> corpse = murderInvestigation.getCorpse();

            if(corpse instanceof PlayerCorpse playerCorpse){
                return playerCorpse.getNPC().getUniqueIdentifier().equals(npc.getUniqueIdentifier());
            }else{
                return false;
            }
        }).findAny();

        optionalMurderInvestigation.ifPresent(investigation -> new HomelandSecurityCorpseInteractEvent(player, investigation).callEvent());
    }


}
