package net.democracycraft.homelandSecurity.api.gameplay.tool;

import io.papermc.paper.dialog.Dialog;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface MenuTool<EventType extends Event> extends Tool<EventType> {

    @NotNull Dialog getMenu();

}
