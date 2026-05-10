package net.democracycraft.homelandSecurity.api.gameplay.tool.item;

import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerCooldownTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;

public interface TaserTool extends ItemTool<PlayerInteractAtEntityEvent>, PlayerEffectTool<PlayerInteractAtEntityEvent>, PlayerCooldownTool<PlayerInteractAtEntityEvent> {
}
