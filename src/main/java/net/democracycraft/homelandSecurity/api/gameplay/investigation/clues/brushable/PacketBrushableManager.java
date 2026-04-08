package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public interface PacketBrushableManager {
    void register(PacketBrushableAdapter adapter);

    void removeAdapter(Location location);

    @NotNull Optional<WrappedBlockState> get(World world, Vector3i pos);

    @NotNull Optional<Block> getBlock(World world, Vector3i pos);

    void setProgress(Block pos, int stage);

    float getStage(Block pos);

    @NotNull Optional<BrushableAnimator> getAnimator(Block block);

    /**
     * Gets the PacketBrushableAdapter at the given world and position.
     *
     * @param world the world
     * @param pos   the position
     * @return an Optional containing the adapter, or empty if not found
     */
    @NotNull Optional<PacketBrushableAdapter> getAdapter(World world, Vector3i pos);

    void restoreAll();

}
