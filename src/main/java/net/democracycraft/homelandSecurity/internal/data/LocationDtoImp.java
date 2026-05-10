package net.democracycraft.homelandSecurity.internal.data;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record LocationDtoImp(
        double x,
        double y,
        double z,
        UUID world
) implements LocationDto {
    @Nullable
    @Override
    public Location asBukkitLocation() {
        World bukkitWorld = Bukkit.getWorld(world);

        if(bukkitWorld != null) {
            return new Location(bukkitWorld, x, y, z);
        }
        return null;
    }
}
