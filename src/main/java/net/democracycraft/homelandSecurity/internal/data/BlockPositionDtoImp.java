package net.democracycraft.homelandSecurity.internal.data;

import net.democracycraft.homelandSecurity.api.data.BlockPositionDto;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record BlockPositionDtoImp(int x, int y, int z, UUID world) implements BlockPositionDto {
    @Nullable
    @Override
    public Location asBukkitLocation() {
        World bukkitWorld = Bukkit.getWorld(world);
        if (bukkitWorld != null) {
            return new Location(bukkitWorld, x, y, z);
        }
        return null;
    }

}
