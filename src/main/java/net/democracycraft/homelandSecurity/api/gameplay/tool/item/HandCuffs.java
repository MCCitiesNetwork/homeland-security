package net.democracycraft.homelandSecurity.api.gameplay.tool.item;

import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.RunnableTool;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;

public interface HandCuffs extends ItemTool<PlayerInteractAtEntityEvent>, PlayerEffectTool<PlayerInteractAtEntityEvent>, RunnableTool<PlayerInteractAtEntityEvent> {
}
