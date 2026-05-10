package net.democracycraft.homelandSecurity.api.gameplay.tool.item;

import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.RunnableTool;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;

public interface HandCuffs extends ItemTool<PlayerInteractAtEntityEvent>, PlayerEffectTool<PlayerInteractAtEntityEvent>, RunnableTool<PlayerInteractAtEntityEvent> {
}
