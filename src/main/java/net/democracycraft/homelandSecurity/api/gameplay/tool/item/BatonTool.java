package net.democracycraft.homelandSecurity.api.gameplay.tool.item;

import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public interface BatonTool extends ItemTool<EntityDamageByEntityEvent>, PlayerEffectTool<EntityDamageByEntityEvent> {
}