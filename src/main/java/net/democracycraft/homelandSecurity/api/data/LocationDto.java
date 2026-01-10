package net.democracycraft.homelandSecurity.api.data;

import net.democracycraft.homelandSecurity.internal.data.LocationDtoImp;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface LocationDto extends Dto {
    double x();

    double y();

    double z();

    @NotNull UUID world();

    @Nullable Location asBukkitLocation();

    @NotNull
    @Contract("_ -> new")
    static LocationDto of(@NotNull Location location) {
        return new LocationDtoImp(location.getX(), location.getY(), location.getZ(), location.getWorld().getUID());
    }

    @Contract("_, _, _, _ -> new")
    static @NotNull LocationDto of(@NotNull World world, double x, double y, double z) {
        return new LocationDtoImp(x, y, z, world.getUID());
    }

    @Contract("_, _, _, _ -> new")
    static @NotNull LocationDto of(@NotNull UUID world, double x, double y, double z) {
        return new LocationDtoImp(x, y, z, world);
    }

    @Contract("_, _, _, _ -> new")
    static @NotNull LocationDto of(@NotNull World world, int x, int y, int z) {
        return new LocationDtoImp(x, y, z, world.getUID());
    }

    @Contract("_, _, _, _ -> new")
    static @NotNull LocationDto of(@NotNull UUID world, int x, int y, int z) {
        return new LocationDtoImp(x, y, z, world);
    }
}
