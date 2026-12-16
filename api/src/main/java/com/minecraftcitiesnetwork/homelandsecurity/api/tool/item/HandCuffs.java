package com.minecraftcitiesnetwork.homelandsecurity.api.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ItemTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerEffectTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.RunnableTool;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;

public interface HandCuffs
        extends ItemTool<PlayerInteractAtEntityEvent>, PlayerEffectTool<PlayerInteractAtEntityEvent>, RunnableTool<PlayerInteractAtEntityEvent> {
}
