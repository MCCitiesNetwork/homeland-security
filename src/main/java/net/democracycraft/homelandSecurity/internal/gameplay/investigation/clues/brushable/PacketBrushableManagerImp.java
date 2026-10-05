package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import net.democracycraft.homelandSecurity.api.data.BlockPositionDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAnimator;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PacketBrushableManagerImp implements PacketBrushableManager {

    private final Map<BlockPositionDto, PacketBrushableAdapter> adapters = new ConcurrentHashMap<>();


    // Register fake state by adapter
    @Override
    public void register(@NotNull PacketBrushableAdapter adapter) {
        adapters.put(BlockPositionDto.of(adapter.getLocation()), adapter);
    }

    @Override
    public void removeAdapter(@NotNull Location location) {
        PacketBrushableAdapter adapter = findAdapter(location);
        if (adapter == null) {
            return;
        }
        removeAdapter(adapter);
    }

    // Get fake state by world + position
    @Override
    public @NotNull Optional<WrappedBlockState> get(@NotNull World world, @NotNull Vector3i pos) {
        return findAdapterOptional(world, pos)
                .map(adapter -> adapter.getBlockChangePacket().getBlockState());
    }

    @Override
    public @NotNull Optional<PacketBrushableAdapter> getAdapter(@NotNull World world, @NotNull Vector3i pos) {
        return findAdapterOptional(world, pos);
    }

    // Update brush progress and animator
    @Override
    public void setProgress(@NotNull Block pos, int stage) {
        PacketBrushableAdapter adapter = getPacketBrushableAdapterFromBlock(pos);

        if (adapter == null) {
            return;
        }

        BrushableAnimator animator = adapter.getAnimator();

        // Spawn the animator when brushing starts (stage > 0)
        if (stage > 0 && !animator.isSpawned()) {
            animator.spawn();
        }

        // If stage is 0 and animator is spawned, remove it (player stopped brushing)
        if (stage == 0 && animator.isSpawned()) {
            animator.remove();
            return;
        }

        // Update the stage if spawned
        if (animator.isSpawned()) {
            animator.getItemDisplay().ifPresent(display -> {
                ItemStack item = display.getItemStack();
                if (item.isEmpty()) {
                    animator.remove();
                } else {
                    animator.setStage(stage);
                }
            });
        }
    }

    @Override
    public float getStage(@NotNull Block pos) {

        PacketBrushableAdapter adapter = getPacketBrushableAdapterFromBlock(pos);

        if (adapter == null) {
            return 0;
        }

        return adapter.getAnimator().getStage();
    }

    @Override
    public @NotNull Optional<BrushableAnimator> getAnimator(@NotNull Block block) {
        return Optional.ofNullable(getPacketBrushableAdapterFromBlock(block))
                .map(PacketBrushableAdapter::getAnimator);
    }

    @Override
    public @NotNull Collection<PacketBrushableAdapter> getAdaptersInChunk(@NotNull UUID worldUniqueIdentifier, int chunkX, int chunkZ) {
        if (adapters.isEmpty()) {
            return List.of();
        }
        List<PacketBrushableAdapter> inChunk = new ArrayList<>();
        for (Map.Entry<BlockPositionDto, PacketBrushableAdapter> entry : adapters.entrySet()) {
            BlockPositionDto position = entry.getKey();
            if ((position.x() >> 4) == chunkX
                    && (position.z() >> 4) == chunkZ
                    && position.world().equals(worldUniqueIdentifier)) {
                inChunk.add(entry.getValue());
            }
        }
        return inChunk;
    }

    @Override
    public void restoreAll() {
        for (PacketBrushableAdapter adapter : adapters.values()) {
            adapter.restore();
        }
    }

    private PacketBrushableAdapter getPacketBrushableAdapterFromBlock(@NotNull Block block) {
        BlockPositionDto targetLocation = BlockPositionDto.of(block);
        return adapters.get(targetLocation);
    }

    /**
     * Puts the original block back, then stops masking it - in that order and in the same tick.
     * <p>
     * The restore used to run five ticks after the adapter was unregistered. For those ticks the
     * real block was there with nothing masking it, so any update to it showed players the sand.
     * And a scene that cleared its clues restored them itself as well, so the late restore came
     * second - and if a new search had placed the clue again in between, it put the old block back
     * under a live clue that could then never be brushed.
     */
    @Override
    public void removeAdapter(@NotNull PacketBrushableAdapter adapter) {
        adapter.restore();
        adapters.remove(BlockPositionDto.of(adapter.getLocation()), adapter);
    }

    private @NotNull Optional<PacketBrushableAdapter> findAdapterOptional(@NotNull World world, @NotNull Vector3i pos) {
        // Asked for every block update sent to every player; most servers have no open scene.
        if (adapters.isEmpty()) {
            return Optional.empty();
        }
        BlockPositionDto targetLocation = BlockPositionDto.of(world, pos.getX(), pos.getY(), pos.getZ());
        return Optional.ofNullable(adapters.get(targetLocation));
    }

    private PacketBrushableAdapter findAdapter(@NotNull Location location) {
        BlockPositionDto targetLocation = BlockPositionDto.of(location);
        return adapters.get(targetLocation);
    }
}
