package com.minecraftcitiesnetwork.homelandsecurity.npc;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.HomelandSecurityCorpseInteractEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.HomelandSecurityNPCInteractEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.EntityNPC;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Optional;

/**
 * Listener responsible for creating corpse interaction events when NPCs match a corpse's NPC.
 */
public final class NPCInteractionListener implements Listener {
    private final @NotNull Supplier<NPCManager> npcManager;
    private final @NotNull Supplier<InvestigationManager> investigationManager;

    public NPCInteractionListener(@NotNull Supplier<NPCManager> npcManager, @NotNull Supplier<InvestigationManager> investigationManager) {
        this.npcManager = npcManager;
        this.investigationManager = investigationManager;
    }

    /**
     * Every corpse is a real entity, so clicking one produces a Bukkit interact event. It is turned
     * into a {@link HomelandSecurityNPCInteractEvent} here, so the corpse resolution below stays the
     * single implementation for every corpse type. An entity NPC is registered under its entity's
     * UUID, so the click finds it in one lookup.
     */
    @EventHandler
    public void onPlayerInteractEntity(@NotNull PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // the event fires once per hand
        }

        Optional<NPC> clicked = npcManager.get().getNPCById(event.getRightClicked().getUniqueId());
        if (clicked.isPresent() && clicked.orElseThrow() instanceof EntityNPC<?> entityNPC) {
            // A corpse is scenery, not a mob: without this cancel, vanilla answers the click - a
            // horse or camel corpse mounts the player, a donkey opens its chest, food feeds it. Our
            // own interact event still fires below.
            event.setCancelled(true);
            new HomelandSecurityNPCInteractEvent(event.getPlayer(), entityNPC).callEvent();
        }
    }

    @EventHandler
    public void onInteract(@NotNull HomelandSecurityNPCInteractEvent event) {
        NPC npc = event.npc();
        Player player = event.player();

        Optional<MurderInvestigation> optionalMurderInvestigation = investigationManager.get()
                .getInvestigationsByType(MurderInvestigation.class).stream()
                .filter(murderInvestigation -> matchesCorpseNPC(murderInvestigation.corpse(), npc))
                .findAny();

        optionalMurderInvestigation.ifPresent(investigation -> new HomelandSecurityCorpseInteractEvent(player, investigation).callEvent());
    }

    /**
     * Whether the clicked NPC is the one representing this corpse. Player corpses and entity
     * corpses expose their NPC separately, so both are checked here rather than at each call site.
     */
    private boolean matchesCorpseNPC(@NotNull Corpse<?> corpse, @NotNull NPC npc) {
        // The peek, never the builder: a corpse whose body was never spawned cannot be the clicked
        // one, and looking at it must not put a body into the world.
        Optional<NPC> corpseNPC = switch (corpse) {
            case PlayerCorpse playerCorpse -> playerCorpse.spawnedNPC();
            case EntityCorpse<?> entityCorpse -> entityCorpse.spawnedNPC();
            default -> Optional.empty();
        };

        return corpseNPC.filter(spawned -> spawned.uniqueIdentifier().equals(npc.uniqueIdentifier())).isPresent();
    }


}
