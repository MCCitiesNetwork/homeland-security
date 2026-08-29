package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;

public class BatonDamageListener implements Listener {

    private final HomelandSecurity plugin;

    public BatonDamageListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDamageByEntity(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player actorPlayer)) {
            return;
        }

        // Police equipment: same gate the taser enforces.
        if (!HomelandSecurityPermission.OFFICER.has(actorPlayer)) {
            return;
        }

        ItemStack itemInMainHand = actorPlayer.getInventory().getItemInMainHand();
        if (itemInMainHand.isEmpty()) {
            return;
        }

        ItemMeta itemMeta = itemInMainHand.getItemMeta();
        if (itemMeta == null) {
            return;
        }

        PersistentDataContainer pdc = itemMeta.getPersistentDataContainer();
        Collection<? extends Tool<?>> tools = plugin.getToolRegistry().getToolsByEventClass(EntityDamageByEntityEvent.class);

        for (Tool<?> tool : tools) {
            if (!(tool instanceof ItemTool<?>)) {
                continue;
            }

            if (pdc.has(tool.getNamespaceKey())) {
                @SuppressWarnings("unchecked")
                Tool<EntityDamageByEntityEvent> damageTool = (Tool<EntityDamageByEntityEvent>) tool;
                damageTool.activate(actorPlayer, event);
            }
        }
    }
}