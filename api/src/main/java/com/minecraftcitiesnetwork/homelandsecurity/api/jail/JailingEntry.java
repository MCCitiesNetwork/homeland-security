package com.minecraftcitiesnetwork.homelandsecurity.api.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface JailingEntry {

    @NotNull
    Player officer();

    @NotNull
    Player processed();

    @NotNull
    Region region();

}
