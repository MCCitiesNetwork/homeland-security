package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface BlockTool<T, EventType extends Event> extends Tool<T, EventType> {

    @NotNull Block getBlock();

}
