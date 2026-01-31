package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAnimator;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.internal.data.config.game.BrushableAdapterConfig;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BrushableBlock;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public class PacketBrushableAdapterImp extends BrushableAdapterImp implements PacketBrushableAdapter {

    private final WrapperPlayServerBlockChange blockChangePacket;
    private final BrushableAnimator animator;

    public PacketBrushableAdapterImp(@NotNull Location location, @NotNull ItemStack item, @NotNull BrushableAdapterConfig config) {
        super(location, item, config);

        this.blockChangePacket = buildPacket(snapshot);
        this.animator = new BrushableAnimatorImp(brushItem,location);
    }

    @Override
    public @NotNull Location getLocation() {
        return location;
    }

    @Override
    public @NotNull WrapperPlayServerBlockChange getBlockChangePacket() {
        return blockChangePacket;
    }

    @Override
    public @NotNull BrushableAnimator getAnimator() {
        return animator;
    }


    /**
     * Applies the brushable block state to the world at the specified location.
     * Note: Register the adapter with {@link PacketBrushableManagerImp} after applying.
     */
    @Override
    public void apply() {
        Block block = location.getBlock();

        block.setType(Material.SUSPICIOUS_SAND, false);

        BrushableBlock brushable = (BrushableBlock) block.getState();
        brushable.setItem(brushItem);
        brushable.update(true, false);
    }

    private @NonNull WrapperPlayServerBlockChange buildPacket(BlockData data){

        var pos = SpigotConversionUtil.fromBukkitLocation(location);

        WrappedBlockState state =  SpigotConversionUtil.fromBukkitBlockData(data);

        return PacketBrushableAdapterFactory.fakeBlock(pos.getPosition().toVector3i(), state);
    }

    @Override
    public void setBrushItem(@NonNull ItemStack item) {
        super.setBrushItem(item);
        this.animator.setItem(item);
    }
}
