package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.api.gameplay.tool.BlockTool;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class BlockToolImp<ParameterType, EventType extends Event> extends ToolImp<ParameterType, EventType> implements BlockTool<ParameterType, EventType> {

    private final Block block;

    public BlockToolImp(KeyedDescribable describable, Block block) {
        super(describable);
        this.block = block;
    }

    @Override
    public @NotNull Block getBlock() {
        return block;
    }
}
