package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.tool;

import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.ToolMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;

public abstract class ToolMenu<ToolType extends Tool<?,?>, ToolMenuConfigType extends ToolMenuConfig> extends HomelandSecurityMenu<ToolMenuConfigType> {

    protected final ToolType tool;

    protected ToolMenu(ToolType tool, ToolMenuConfigType config) {
        super(config);
        this.tool = tool;
    }

    @DialogBody(id = "tool_title", order = 1) // should respect order for child classes
    public PlainMessageDialogBody getToolTitle(){
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(tool.getKeyedDescribable().describable().name());
    }

    @DialogBody(id = "tool_description", order = 3) // should respect order for child classes
    public PlainMessageDialogBody getToolDescription(){
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(tool.getKeyedDescribable().describable().description());
    }
}