package com.minecraftcitiesnetwork.homelandsecurity.api.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ItemTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerCooldownTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerEffectTool;
import org.bukkit.event.player.PlayerInteractEvent;

public interface PepperSprayTool extends ItemTool<PlayerInteractEvent>, PlayerEffectTool<PlayerInteractEvent>, PlayerCooldownTool<PlayerInteractEvent> {
}
