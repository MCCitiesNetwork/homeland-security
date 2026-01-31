package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool;

import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.tool.BlockTool;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.BlockToolMenuConfig;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public abstract class BlockToolMenu<BlockToolType extends BlockTool, BlockToolMenuConfigType extends BlockToolMenuConfig> extends ToolMenu<BlockToolType, BlockToolMenuConfigType>{

    private final ItemStack blockStack;

    protected BlockToolMenu(BlockToolType tool, BlockToolMenuConfigType config) {
        super(tool, config);
        Material type = tool.getBlock().getType();
        if (type.isAir()) {
            type = Material.STONE;
        }
        this.blockStack = new ItemStack(type);
    }


    @DialogBody(id = "block_tool_display", order = 2)
    public ItemDialogBody getBlockToolDisplay() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.item(blockStack)
                .showTooltip(true)
                .showDecorations(true)
                .width(config.getBlockDisplayWidth())
                .height(config.getBlockDisplayHeight())
                .build();
    }
}
