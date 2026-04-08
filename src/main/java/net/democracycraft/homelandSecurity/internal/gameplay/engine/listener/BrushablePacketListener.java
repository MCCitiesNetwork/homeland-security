package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.BrushableClueRevealEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueBrushEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

public class BrushablePacketListener extends PacketListenerAbstract {

    private final HomelandSecurity plugin;
    private final PacketBrushableManager packetBrushableManagerImp;

    public BrushablePacketListener(@NotNull HomelandSecurity plugin, @NotNull PacketBrushableManager brushableManager) {
        super(PacketListenerPriority.HIGH);
        this.plugin = plugin;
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

        Optional<WrappedBlockState> fake = packetBrushableManagerImp.get(player.getWorld(), pos);
        if (fake.isEmpty()) return;

        packet.setBlockState(fake.get());
        event.markForReEncode(true);
    }

    private void handleBlockChangeProgress(@NonNull PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        WrapperPlayServerBlockChange packet = new WrapperPlayServerBlockChange(event);
        Vector3i pos = packet.getBlockPosition();

        Optional<Block> originalBlockOpt = packetBrushableManagerImp.getBlock(player.getWorld(), pos);
        if (originalBlockOpt.isPresent()) {
            Block originalBlock = originalBlockOpt.get();
            Optional<PacketBrushableAdapter> adapterOpt = packetBrushableManagerImp.getAdapter(player.getWorld(), pos);

            new BukkitRunnable() {
                @Override
                public void run() {
                    setProgress(originalBlock, player, adapterOpt.orElse(null));
                }
            }.runTask(plugin);
        }

        Optional<WrappedBlockState> fake = packetBrushableManagerImp.get(player.getWorld(), pos);
        if (fake.isEmpty()) return;

        packet.setBlockState(fake.get());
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

    private void setProgress(@NonNull Block originalBlock, @NotNull Player player, PacketBrushableAdapter adapter) {
        if (originalBlock.getBlockData() instanceof Brushable brushable) {
            int dustedStage = brushable.getDusted();
            int maxDusted = brushable.getMaximumDusted();

            packetBrushableManagerImp.setProgress(originalBlock, dustedStage);

            // Fire ClueBrushEvent when progress increases (but not at max - that's reveal)
            if (adapter != null && dustedStage > 0 && dustedStage < maxDusted) {
                Optional<Clue<?>> clueOpt = adapter.getClue();
                Optional<Investigation<?, ?>> investigationOpt = adapter.getInvestigation();

                if (clueOpt.isPresent() && investigationOpt.isPresent()) {
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            ClueBrushEvent brushEvent = new ClueBrushEvent(player, clueOpt.get(), investigationOpt.get());
                            Bukkit.getPluginManager().callEvent(brushEvent);
                        }
                    }.runTask(plugin);
                }
            }

            // Fire BrushableClueRevealEvent when brushable reaches max dusted stage
            if (adapter != null && dustedStage >= maxDusted) {
                Optional<Clue<?>> clueOpt = adapter.getClue();
                if (clueOpt.isPresent()) {
                    // Mark as revealed immediately
                    adapter.setRevealed(true);

                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            BrushableClueRevealEvent revealEvent = new BrushableClueRevealEvent(
                                    player,
                                    adapter,
                                    originalBlock.getLocation()
                            );
                            Bukkit.getPluginManager().callEvent(revealEvent);

                            plugin.getLogger().info("[BrushablePacketListener] Fired BrushableClueRevealEvent for clue: "
                                    + clueOpt.get().getUniqueIdentifier() + " by player: " + player.getName()
                                    + " (stage reached max: " + dustedStage + "/" + maxDusted + ")");

                            // Drop the item at the brushable location
                            dropClueItem(adapter, originalBlock.getLocation());

                            // Remove the adapter after revealing
                            packetBrushableManagerImp.removeAdapter(originalBlock.getLocation());
                        }
                    }.runTask(plugin);
                }
            }
        }
    }

    /**
     * Drops the clue item at the specified location when brushing is complete.
     */
    private void dropClueItem(@NotNull PacketBrushableAdapter adapter, @NotNull Location location) {
        ItemStack item = adapter.getItem().clone();
        item.setAmount(1);
        if (!item.isEmpty()) {
            // Drop the item slightly above the block
            Location dropLocation = location.clone().add(0.5, 1.0, 0.5);
            location.getWorld().dropItemNaturally(dropLocation, item.clone());
            plugin.getLogger().info("[BrushablePacketListener] Dropped clue item at " + dropLocation);
        }
    }
}