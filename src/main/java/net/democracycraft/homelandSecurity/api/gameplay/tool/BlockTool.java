package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface BlockTool<ParameterType, EventType extends Event> extends Tool<ParameterType, EventType> {

    @NotNull Block getBlock();

}
