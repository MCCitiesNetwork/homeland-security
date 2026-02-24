package net.democracycraft.homelandSecurity.api.gameplay.roles;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

public interface CrimeRole extends EntityRole {

    @NotNull Location getLocationAtCrime();

}
