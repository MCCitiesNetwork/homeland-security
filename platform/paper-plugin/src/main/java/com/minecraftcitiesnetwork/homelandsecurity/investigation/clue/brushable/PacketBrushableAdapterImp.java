package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.BrushableAnimator;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BrushableBlock;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class PacketBrushableAdapterImp extends BrushableAdapterImp implements PacketBrushableAdapter {

    private final @NotNull WrapperPlayServerBlockChange blockChangePacket;
    private final @NotNull BrushableAnimator animator;
    private final @Nullable Clue<?> clue;
    private final @Nullable Investigation<?, ?> investigation;
    private boolean revealed = false;

    /** An adapter that belongs to no clue and no case. */
    public PacketBrushableAdapterImp(
            @NotNull Location location,
            @NotNull ItemStack item,
            @NotNull ItemStack originalItem,
            @NotNull InvestigationHost plugin) {
        super(location, item, originalItem, plugin);

        this.blockChangePacket = buildPacket(snapshot);
        this.animator = new BrushableAnimatorImp(plugin.plugin(), brushItem, location);
        this.clue = null;
        this.investigation = null;
    }

    public PacketBrushableAdapterImp(
            @NotNull Location location,
            @NotNull ItemStack item,
            @NotNull ItemStack originalItem,
            @NotNull Clue<?> clue,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationHost plugin) {
        super(location, item, originalItem, plugin);

        this.blockChangePacket = buildPacket(snapshot);
        this.animator = new BrushableAnimatorImp(plugin.plugin(), brushItem, location);
        this.clue = clue;
        this.investigation = investigation;
    }

    @Override
    public @NotNull Location location() {
        return location;
    }

    @Override
    public @NotNull WrapperPlayServerBlockChange blockChangePacket() {
        return blockChangePacket;
    }

    @Override
    public @NotNull BrushableAnimator animator() {
        return animator;
    }

    /**
     * Removes the animator's reveal display as well.
     * <p>
     * This adapter owns two displays: the base one this class inherits, and the animator's, which
     * is spawned when the clue starts being uncovered. Only the base one was removed on restore, so
     * every brushed clue left its reveal display standing after the scene was cleaned up.
     */
    @Override
    public void restore() {
        animator.remove();
        super.restore();
    }

    @Override
    public @NotNull Optional<Clue<?>> clue() {
        return Optional.ofNullable(clue);
    }

    @Override
    public @NotNull Optional<Investigation<?, ?>> investigation() {
        return Optional.ofNullable(investigation);
    }


    /**
     * Applies the brushable block state to the world at the specified location.
     * Note: Register the adapter with {@link PacketBrushableManagerImp} after applying.
     */
    @Override
    public void apply(@NotNull Player @NotNull ... players) {
        // Journaled before the block changes: a crash after this line can always be swept on boot.
        plugin.brushableRestoreJournal().record(location, originalBlockData());

        if(itemDisplay != null){
            if(!itemDisplay.isValid()){
                this.respawnDisplay();
            }
        }
        Block block = location.getBlock();

        block.setType(Material.SUSPICIOUS_SAND, false);
        applied = true;

        BrushableBlock brushable = (BrushableBlock) block.getState();
        // Exactly one: vanilla drops the whole stack when the brushing completes, and that drop is
        // the clue coming out.
        brushable.setItem(brushItem.asOne());
        brushable.update(true, false);

        plugin.plugin().getServer().getScheduler().runTaskLater(plugin.plugin(), () -> {
            for (Player player : players) {
                refresh(player);
            }
        }, 2L);

    }

    private @NotNull WrapperPlayServerBlockChange buildPacket(@NotNull BlockData data){

        var pos = SpigotConversionUtil.fromBukkitLocation(location);

        WrappedBlockState state =  SpigotConversionUtil.fromBukkitBlockData(data);

        return PacketBrushableAdapterFactory.fakeBlock(pos.getPosition().toVector3i(), state);
    }

    @Override
    public void setBrushItem(@NotNull ItemStack item) {
        super.setBrushItem(item);
        this.animator.setItem(item);
    }

    @Override
    public @NotNull PacketBrushableAdapter rebuildAt(@NotNull Location newLocation) {
        // Apply has not run here, so this only clears the displays and leaves the old spot alone.
        restore();
        if (clue == null || investigation == null) {
            return new PacketBrushableAdapterImp(newLocation, brushItem, originalItem, plugin);
        }
        return new PacketBrushableAdapterImp(newLocation, brushItem, originalItem, clue, investigation, plugin);
    }

    @Override
    public boolean isHidden() {
        return !revealed;
    }

    @Override
    public void refresh(@NotNull Player player) {
        plugin.packetEventsAPI().getPlayerManager().sendPacket(player, blockChangePacket);
    }


    @Override
    public void setRevealed(boolean revealed) {
        this.revealed = revealed;
    }

    @Override
    public boolean isRevealed() {
        return revealed;
    }
}
