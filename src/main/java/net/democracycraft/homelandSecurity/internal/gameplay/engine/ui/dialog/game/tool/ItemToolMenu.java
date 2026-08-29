package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool;

import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.ItemToolMenuConfig;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;

public abstract class ItemToolMenu<ItemToolType extends ItemTool<? extends Event>, ItemToolMenuConfigType extends ItemToolMenuConfig> extends ToolMenu<ItemToolType, ItemToolMenuConfigType> {

    private final ItemStack itemStack;

    protected ItemToolMenu(ItemToolType tool, ItemToolMenuConfigType config) {
        super(tool, config);
        itemStack = tool.getItemStack();
    }

    @DialogBody(id = "item_tool_display", order = 2)
    public ItemDialogBody getItemToolDisplayBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.item(itemStack)
                .showTooltip(true)
                .showDecorations(true)
                .width(config.getItemDisplayWidth())
                .height(config.getItemDisplayHeight())
                .build();
    }
}
