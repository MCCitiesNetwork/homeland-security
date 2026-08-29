package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface PacketBrushableManager {
    void register(@NotNull PacketBrushableAdapter adapter);

    void removeAdapter(@NotNull Location location);

    @NotNull Optional<WrappedBlockState> get(@NotNull World world, @NotNull Vector3i pos);

    @NotNull Optional<Block> getBlock(@NotNull World world, @NotNull Vector3i pos);

    void setProgress(@NotNull Block pos, int stage);

    float getStage(@NotNull Block pos);

    @NotNull Optional<BrushableAnimator> getAnimator(@NotNull Block block);

    /**
     * Gets the PacketBrushableAdapter at the given world and position.
     *
     * @param world the world
     * @param pos   the position
     * @return an Optional containing the adapter, or empty if not found
     */
    @NotNull Optional<PacketBrushableAdapter> getAdapter(@NotNull World world, @NotNull Vector3i pos);

    /**
     * Gets every registered adapter whose block lies in the given chunk. Position-only work on the
     * registry, safe from any thread.
     *
     * @param worldUniqueIdentifier the world the chunk belongs to
     * @param chunkX                the chunk x coordinate
     * @param chunkZ                the chunk z coordinate
     * @return the adapters in that chunk, empty when none
     */
    @NotNull Collection<PacketBrushableAdapter> getAdaptersInChunk(@NotNull UUID worldUniqueIdentifier, int chunkX, int chunkZ);

    void restoreAll();

}
