package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAnimator;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.internal.data.config.game.BrushableAdapterConfig;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BrushableBlock;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

public class PacketBrushableAdapterImp extends BrushableAdapterImp implements PacketBrushableAdapter {

    private final WrapperPlayServerBlockChange blockChangePacket;
    private final BrushableAnimator animator;
    private final Clue<?> clue;
    private final Investigation<?, ?> investigation;
    private boolean revealed = false;

    public PacketBrushableAdapterImp(
            @NotNull Location location,
            @NotNull ItemStack item,
            @NotNull ItemStack originalItem,
            @NotNull BrushableAdapterConfig config,
            @Nullable Clue<?> clue,
            @Nullable Investigation<?, ?> investigation,
            @NotNull HomelandSecurity plugin
    ) {
        super(location, item, originalItem, config, plugin);

        this.blockChangePacket = buildPacket(snapshot);
        this.animator = new BrushableAnimatorImp(brushItem, location);
        this.clue = clue;
        this.investigation = investigation;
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
    public @NotNull Optional<Clue<?>> getClue() {
        return Optional.ofNullable(clue);
    }

    @Override
    public @NotNull Optional<Investigation<?, ?>> getInvestigation() {
        return Optional.ofNullable(investigation);
    }


    /**
     * Applies the brushable block state to the world at the specified location.
     * Note: Register the adapter with {@link PacketBrushableManagerImp} after applying.
     */
    @Override
    public void apply(@NotNull HomelandSecurity api, @NotNull Player @NotNull ... players) {
        // Journaled before the block changes: a crash after this line can always be swept on boot.
        api.getBrushableRestoreJournal().record(location, getOriginalBlockData());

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

        plugin.getServer().getScheduler().runTaskLater(api, () -> {
            for (Player player : players) {
                refresh(player, api);
            }
        }, 2L);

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

    @Override
    public @NotNull PacketBrushableAdapter rebuildAt(@NotNull Location newLocation) {
        // Apply has not run here, so this only clears the displays and leaves the old spot alone.
        restore();
        return new PacketBrushableAdapterImp(newLocation, brushItem, originalItem, config, clue, investigation, plugin);
    }

    @Override
    public boolean isHidden() {
        return !revealed;
    }

    @Override
    public void refresh(@NotNull Player player, @NotNull HomelandSecurity plugin) {
        plugin.getPacketEventsAPI().getPlayerManager().sendPacket(player, blockChangePacket);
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
