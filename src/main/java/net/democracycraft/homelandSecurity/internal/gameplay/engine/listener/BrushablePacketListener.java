package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BrushableBlock;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public class BrushablePacketListener extends PacketListenerAbstract {

    private final PacketBrushableManager packetBrushableManagerImp;

    public BrushablePacketListener(PacketBrushableManager brushableManager) {
        super(PacketListenerPriority.HIGH);
        this.packetBrushableManagerImp = brushableManager;
    }

    @Override
    public void onPacketSend(@NotNull PacketSendEvent event) {
       if (event.getPacketType() == PacketType.Play.Server.BLOCK_CHANGE) {
            handleBlockChange(event);
            handleBlockChangeProgress(event);
           handleBrushableRefresh(event);
        }
    }

    private void handleBlockChange(@NonNull PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        WrapperPlayServerBlockChange packet = new WrapperPlayServerBlockChange(event);
        Vector3i pos = packet.getBlockPosition();

        WrappedBlockState fake = packetBrushableManagerImp.get(player.getWorld(), pos);
        if (fake == null) return;

        packet.setBlockState(fake);
        event.markForReEncode(true);
    }

    private void handleBlockChangeProgress(@NonNull PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        WrapperPlayServerBlockChange packet = new WrapperPlayServerBlockChange(event);
        Vector3i pos = packet.getBlockPosition();

        Block originalBlock = packetBrushableManagerImp.getBlock(player.getWorld(), pos);
        if (originalBlock != null){
            checkItemExtraction(originalBlock);

            new BukkitRunnable() {
                @Override
                public void run() {
                    setProgress(originalBlock);
                }
            }.runTask(HomelandSecurity.getInstance());
        }
      

        WrappedBlockState fake = packetBrushableManagerImp.get(player.getWorld(), pos);
        if (fake == null) return;

        packet.setBlockState(fake);
        event.markForReEncode(true);
    }

    private void handleBrushableRefresh(@NonNull PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        WrapperPlayServerBlockChange packet = new WrapperPlayServerBlockChange(event);
        Vector3i pos = packet.getBlockPosition();
        Block block = player.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ());

        if (block.getType() == Material.SAND || block.getType() == Material.GRAVEL) {

            packetBrushableManagerImp.removeAdapter(block.getLocation());
        }

        event.markForReEncode(true);
    }

    private void setProgress(@NonNull Block originalBlock) {
        if (originalBlock.getBlockData() instanceof Brushable brushable) {
            int dustedStage = brushable.getDusted();

            packetBrushableManagerImp.setProgress(originalBlock, dustedStage);
        }
    }

    private void checkItemExtraction(@NotNull Block originalBlock) {
        new BukkitRunnable() {
            @Override
            public void run() {
                if(originalBlock.getState() instanceof BrushableBlock brushableBlock) {
                    ItemStack itemInside = brushableBlock.getItem();

                    if(itemInside.isEmpty()) {
                        packetBrushableManagerImp.removeAdapter(originalBlock.getLocation());
                    }
                }
            }
        }.runTask(HomelandSecurity.getInstance());
    }
}