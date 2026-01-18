package net.democracycraft.homelandSecurity.api.gameplay.tool;

import io.papermc.paper.dialog.Dialog;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface MenuTool<ParameterType, EventType extends Event> extends Tool<ParameterType, EventType> {

    @NotNull Dialog getMenu();

}
