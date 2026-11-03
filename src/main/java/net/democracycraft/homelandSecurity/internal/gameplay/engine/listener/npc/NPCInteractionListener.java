package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.corpse.HomelandSecurityCorpseInteractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.npc.HomelandSecurityNPCInteractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.npc.EntityNPC;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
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

    /**
     * Every corpse is a real entity, so clicking one produces a Bukkit interact event. It is turned
     * into a {@link HomelandSecurityNPCInteractEvent} here, so the corpse resolution below stays the
     * single implementation for every corpse type. An entity NPC is registered under its entity's
     * UUID, so the click finds it in one lookup.
     */
    @EventHandler
    public void onPlayerInteractEntity(@NonNull PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // the event fires once per hand
        }

        if (api.getNPCManager().getNPCById(event.getRightClicked().getUniqueId()) instanceof EntityNPC<?> entityNPC) {
            // A corpse is scenery, not a mob: without this cancel, vanilla answers the click - a
            // horse or camel corpse mounts the player, a donkey opens its chest, food feeds it. Our
            // own interact event still fires below.
            event.setCancelled(true);
            new HomelandSecurityNPCInteractEvent(event.getPlayer(), entityNPC).callEvent();
        }
    }

    @EventHandler
    public void onInteract(@NonNull HomelandSecurityNPCInteractEvent event) {
        NPC npc = event.getNPC();
        Player player = event.getPlayer();

        Optional<MurderInvestigation> optionalMurderInvestigation = api.getInvestigationManager()
                .getInvestigationsByType(MurderInvestigation.class).stream()
                .filter(murderInvestigation -> matchesCorpseNPC(murderInvestigation.getCorpse(), npc))
                .findAny();

        optionalMurderInvestigation.ifPresent(investigation -> new HomelandSecurityCorpseInteractEvent(player, investigation).callEvent());
    }

    /**
     * Whether the clicked NPC is the one representing this corpse. Player corpses and entity
     * corpses expose their NPC separately, so both are checked here rather than at each call site.
     */
    private boolean matchesCorpseNPC(@NonNull Corpse<?> corpse, @NonNull NPC npc) {
        // The peek, never the builder: a corpse whose body was never spawned cannot be the clicked
        // one, and looking at it must not put a body into the world.
        NPC corpseNPC = switch (corpse) {
            case PlayerCorpse playerCorpse -> playerCorpse.getSpawnedNPC();
            case EntityCorpse<?> entityCorpse -> entityCorpse.getSpawnedNPC();
            default -> null;
        };

        return corpseNPC != null && corpseNPC.getUniqueIdentifier().equals(npc.getUniqueIdentifier());
    }


}
