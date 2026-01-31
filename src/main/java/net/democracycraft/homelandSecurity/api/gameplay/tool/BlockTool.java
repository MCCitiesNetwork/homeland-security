package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface BlockTool<EventType extends Event> extends Tool<EventType> {

    @NotNull Block getBlock();

}
