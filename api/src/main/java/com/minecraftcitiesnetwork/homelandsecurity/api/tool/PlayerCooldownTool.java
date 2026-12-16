package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import org.bukkit.event.Event;

public interface PlayerCooldownTool<EventType extends Event> extends Tool<EventType> {

    long cooldownDurationMillis();

}
