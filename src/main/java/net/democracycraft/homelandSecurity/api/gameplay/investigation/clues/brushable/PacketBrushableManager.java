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

    /**
     * Stops treating this position as a clue and puts its original block back, at once. Does
     * nothing when no clue is registered there.
     *
     * @param location the clue's block
     */
    void removeAdapter(@NotNull Location location);

    /**
     * Puts this clue's original block back if it is in the world, clears its displays, and stops
     * treating its position as a clue - unless another clue has since been registered there.
     * Safe for a clue that was never placed or is already restored.
     *
     * @param adapter the clue
     */
    void removeAdapter(@NotNull PacketBrushableAdapter adapter);

    @NotNull Optional<WrappedBlockState> get(@NotNull World world, @NotNull Vector3i pos);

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
