package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.event.Event;

public interface PlayerCooldownTool<EventType extends Event> extends Tool<EventType> {

    long getCooldownDurationMillis();

}
