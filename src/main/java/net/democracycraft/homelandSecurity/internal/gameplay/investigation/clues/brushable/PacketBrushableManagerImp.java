package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.BlockPositionDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAnimator;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class PacketBrushableManagerImp implements PacketBrushableManager {

    private final Map<BlockPositionDto, PacketBrushableAdapter> adapters = new ConcurrentHashMap<>();

    // Register fake state by adapter
    @Override
    public void register(PacketBrushableAdapter adapter) {
        if (adapter != null) {
            adapters.put(BlockPositionDto.of(adapter.getLocation()), adapter);
        }
    }

    @Override
    public void removeAdapter(Location location) {
        PacketBrushableAdapter adapter = findAdapter(location);
        removeAdapter(adapter);
    }

    // Get fake state by world + position
    @Override
    public @NotNull Optional<WrappedBlockState> get(World world, Vector3i pos) {
        return findAdapterOptional(world, pos)
                .map(adapter -> adapter.getBlockChangePacket().getBlockState());
    }

    // Get the original Block by world + position
    @Override
    public @NotNull Optional<Block> getBlock(World world, Vector3i pos) {
        return findAdapterOptional(world, pos)
                .map(adapter -> adapter.location().getBlock());
    }

    @Override
    public @NotNull Optional<PacketBrushableAdapter> getAdapter(World world, Vector3i pos) {
        return findAdapterOptional(world, pos);
    }

    // Update brush progress and animator
    @Override
    public void setProgress(Block pos, int stage) {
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
    public float getStage(Block pos) {

        PacketBrushableAdapter adapter = getPacketBrushableAdapterFromBlock(pos);

        if (adapter == null) {
            return 0;
        }

        return adapter.getAnimator().getStage();
    }

    @Override
    public @NotNull Optional<BrushableAnimator> getAnimator(Block block) {
        return Optional.ofNullable(getPacketBrushableAdapterFromBlock(block))
                .map(PacketBrushableAdapter::getAnimator);
    }

    @Override
    public void restoreAll() {
        for (PacketBrushableAdapter adapter : adapters.values()) {
            adapter.restore();
        }
    }

    private PacketBrushableAdapter getPacketBrushableAdapterFromBlock(Block block) {
        BlockPositionDto targetLocation = BlockPositionDto.of(block);
        return adapters.get(targetLocation);
    }

    private void removeAdapter(PacketBrushableAdapter adapter) {
        if (adapter != null) {
            adapters.remove(BlockPositionDto.of(adapter.getLocation()));
            adapter.getAnimator().remove();

            new BukkitRunnable() {

                @Override
                public void run() {
                    adapter.restore();

                }
            }.runTaskLater(HomelandSecurity.getInstance(), 5L);
        }
    }

    private @NotNull Optional<PacketBrushableAdapter> findAdapterOptional(@NotNull World world, @NotNull Vector3i pos) {
        BlockPositionDto targetLocation = BlockPositionDto.of(world, pos.getX(), pos.getY(), pos.getZ());
        return Optional.ofNullable(adapters.get(targetLocation));
    }

    private PacketBrushableAdapter findAdapter(@NotNull Location location) {
        BlockPositionDto targetLocation = BlockPositionDto.of(location);
        return adapters.get(targetLocation);
    }
}
