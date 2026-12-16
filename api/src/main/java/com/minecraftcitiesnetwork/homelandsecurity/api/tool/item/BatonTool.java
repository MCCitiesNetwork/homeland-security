package com.minecraftcitiesnetwork.homelandsecurity.api.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ItemTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerEffectTool;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public interface BatonTool extends ItemTool<EntityDamageByEntityEvent>, PlayerEffectTool<EntityDamageByEntityEvent> {
}