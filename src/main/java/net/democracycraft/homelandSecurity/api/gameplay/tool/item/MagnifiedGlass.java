package net.democracycraft.homelandSecurity.api.gameplay.tool.item;

import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.RunnableTool;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public interface MagnifiedGlass extends ItemTool<PlayerInteractEvent>, RunnableTool<PlayerInteractEvent> {
}
