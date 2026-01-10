package net.democracycraft.homelandSecurity.api.gameplay.tool;

import io.papermc.paper.dialog.Dialog;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface MenuTool<T, EventType extends Event> extends Tool<T, EventType> {

    @NotNull Dialog getMenu();

}
