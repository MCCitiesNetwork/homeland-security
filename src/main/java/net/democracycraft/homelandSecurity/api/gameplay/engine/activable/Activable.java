package net.democracycraft.homelandSecurity.api.gameplay.engine.activable;

import org.bukkit.entity.Player;

public interface Activable<ParameterType> {

    void activate(ParameterType parameter, Player player);

}
