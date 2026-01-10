package net.democracycraft.homelandSecurity.api.data;

import net.democracycraft.homelandSecurity.internal.data.BlockPositionDtoImp;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface BlockPositionDto extends Dto {
    int x();
    int y();
    int z();
    @NotNull UUID world();

    @Nullable Location asBukkitLocation();

    @NotNull
    @Contract("_ -> new")
    static BlockPositionDto of(@NotNull Location location) {
        return new BlockPositionDtoImp(location.getBlockX(), location.getBlockY(), location.getBlockZ(), location.getWorld().getUID());
    }

    @NotNull
    @Contract("_, _, _, _ -> new")
    static BlockPositionDto of(@NotNull World world, int x, int y, int z) {
        return new BlockPositionDtoImp(x, y, z, world.getUID());
    }

    @NotNull
    @Contract("_, _, _, _ -> new")
    static BlockPositionDto of(@NotNull UUID world, int x, int y, int z) {
        return new BlockPositionDtoImp(x, y, z, world);
    }

    @NotNull
    @Contract("_-> new")
    static  BlockPositionDto of(@NotNull Block block) {
        return new BlockPositionDtoImp(block.getX(), block.getY(), block.getZ(), block.getWorld().getUID());
    }
}
