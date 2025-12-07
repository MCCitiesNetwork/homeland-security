package net.democracycraft.homelandSecurity.api.gameplay.roles;

import org.bukkit.Location;

public interface CrimeRole extends PlayerRole {

    double distanceAtScene();

    Location getLocationAtScene();
}
