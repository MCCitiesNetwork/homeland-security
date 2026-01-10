package net.democracycraft.homelandSecurity.api.gameplay.engine.activable;

import org.bukkit.event.Event;

public interface EventActivable<ParameterType, EventType extends Event> extends Activable<ParameterType>{

    Class<EventType> getEventClass();

}
