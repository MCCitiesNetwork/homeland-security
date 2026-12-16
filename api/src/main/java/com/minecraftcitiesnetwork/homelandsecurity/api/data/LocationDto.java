package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public record LocationDto(
        double x,
        double y,
        double z,
        @NotNull UUID world
) implements Dto {

    @NotNull
    @Contract("_ -> new")
    public static LocationDto of(@NotNull Location location) {
        return new LocationDto(location.getX(), location.getY(), location.getZ(), location.getWorld().getUID());
    }

    @Contract("_, _, _, _ -> new")
    public static @NotNull LocationDto of(@NotNull World world, double x, double y, double z) {
        return new LocationDto(x, y, z, world.getUID());
    }

    @Contract("_, _, _, _ -> new")
    public static @NotNull LocationDto of(@NotNull UUID world, double x, double y, double z) {
        return new LocationDto(x, y, z, world);
    }

    @Contract("_, _, _, _ -> new")
    public static @NotNull LocationDto of(@NotNull World world, int x, int y, int z) {
        return new LocationDto(x, y, z, world.getUID());
    }

    @Contract("_, _, _, _ -> new")
    public static @NotNull LocationDto of(@NotNull UUID world, int x, int y, int z) {
        return new LocationDto(x, y, z, world);
    }

    /** The location in its world, or empty when that world is not loaded. */
    public @NotNull Optional<Location> asBukkitLocation() {
        World bukkitWorld = Bukkit.getWorld(world);

        if(bukkitWorld != null) {
            return Optional.of(new Location(bukkitWorld, x, y, z));
        }
        return Optional.empty();
    }
}
