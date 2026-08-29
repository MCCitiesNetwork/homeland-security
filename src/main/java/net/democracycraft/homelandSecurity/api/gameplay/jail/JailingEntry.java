package net.democracycraft.homelandSecurity.api.gameplay.jail;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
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
