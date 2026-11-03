package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc;

import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Removes NPC entities that come back from the world's files. A live NPC entity is never saved, so
 * any loaded from disk is left over - a pet corpse saved by a version that still saved them, which
 * nothing holds and no case would ever match.
 */
public class StaleNPCCleanupListener implements Listener {

    @EventHandler
    public void onEntitiesLoad(@NotNull EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity.getPersistentDataContainer().has(HomelandSecurityNamespacedKey.ENTITY_NPC.getKey())) {
                entity.remove();
            }
        }
    }
}
