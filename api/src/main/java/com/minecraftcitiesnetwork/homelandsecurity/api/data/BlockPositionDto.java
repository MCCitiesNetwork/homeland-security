package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public record BlockPositionDto(int x, int y, int z, @NotNull UUID world) implements Dto {

    @NotNull
    @Contract("_ -> new")
    public static BlockPositionDto of(@NotNull Location location) {
        return new BlockPositionDto(location.getBlockX(), location.getBlockY(), location.getBlockZ(), location.getWorld().getUID());
    }

    @NotNull
    @Contract("_, _, _, _ -> new")
    public static BlockPositionDto of(@NotNull World world, int x, int y, int z) {
        return new BlockPositionDto(x, y, z, world.getUID());
    }

    @NotNull
    @Contract("_, _, _, _ -> new")
    public static BlockPositionDto of(@NotNull UUID world, int x, int y, int z) {
        return new BlockPositionDto(x, y, z, world);
    }

    @NotNull
    @Contract("_-> new")
    public static  BlockPositionDto of(@NotNull Block block) {
        return new BlockPositionDto(block.getX(), block.getY(), block.getZ(), block.getWorld().getUID());
    }

    /** The location in its world, or empty when that world is not loaded. */
    public @NotNull Optional<Location> asBukkitLocation() {
        World bukkitWorld = Bukkit.getWorld(world);
        if (bukkitWorld != null) {
            return Optional.of(new Location(bukkitWorld, x, y, z));
        }
        return Optional.empty();
    }
}
