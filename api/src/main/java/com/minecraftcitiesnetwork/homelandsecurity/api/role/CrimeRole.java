package com.minecraftcitiesnetwork.homelandsecurity.api.role;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

public interface CrimeRole extends EntityRole {

    @NotNull Location locationAtCrime();

}
