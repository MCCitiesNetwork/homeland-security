package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.BlockTool;
import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class BlockToolImp<ToolConfigType extends KeyedDescribableConfig, EventType extends Event> extends ToolImp<ToolConfigType, EventType> implements BlockTool<EventType> {

    private final Block block;

    public BlockToolImp(@NotNull ToolConfigType config, Class<EventType> eventClass,  @NotNull Block block, @NotNull HomelandSecurity plugin) {
        super(config, eventClass, plugin);
        this.block = block;
    }

    @Override
    public @NotNull Block getBlock() {
        return block;
    }
}
