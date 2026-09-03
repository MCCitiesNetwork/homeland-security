package net.democracycraft.homelandSecurity.api.gameplay.tool.item;

import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerCooldownTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import org.bukkit.event.player.PlayerInteractEvent;

public interface TaserTool extends ItemTool<PlayerInteractEvent>, PlayerEffectTool<PlayerInteractEvent>, PlayerCooldownTool<PlayerInteractEvent> {
}
