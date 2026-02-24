package net.democracycraft.homelandSecurity.api.util.npc;

import java.util.Collection;
import java.util.UUID;

import net.democracycraft.democracyLib.api.data.SkinDto;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface NPC {

    @NotNull UUID getUniqueIdentifier();

    void spawn(@NotNull Player player);

    void despawn(@NotNull Player player);

    void destroy();

    @NotNull Location getLocation();

    @NotNull World getWorld();

    @NotNull Collection<UUID> getViewers();
}
