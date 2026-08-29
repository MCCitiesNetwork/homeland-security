package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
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
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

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

    private void handleBlockChange(@NotNull PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        WrapperPlayServerBlockChange packet = new WrapperPlayServerBlockChange(event);
        Vector3i pos = packet.getBlockPosition();

        Optional<WrappedBlockState> fake = packetBrushableManagerImp.get(player.getWorld(), pos);
        if (fake.isEmpty()) return;

        packet.setBlockState(fake.get());
        event.markForReEncode(true);
    }

    private void handleBlockChangeProgress(@NotNull PacketSendEvent event) {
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
                    setProgress(originalBlock, adapterOpt.orElse(null));
                }
            }.runTask(plugin);
        }

        Optional<WrappedBlockState> fake = packetBrushableManagerImp.get(player.getWorld(), pos);
        if (fake.isEmpty()) return;

        packet.setBlockState(fake.get());
        event.markForReEncode(true);
    }

    private void handleBrushableRefresh(@NotNull PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        WrapperPlayServerBlockChange packet = new WrapperPlayServerBlockChange(event);
        Vector3i pos = packet.getBlockPosition();
        Block block = player.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ());

        if (block.getType() == Material.SAND || block.getType() == Material.GRAVEL) {
            packetBrushableManagerImp.removeAdapter(block.getLocation());
        }

        event.markForReEncode(true);
    }

    private void setProgress(@NotNull Block originalBlock, PacketBrushableAdapter adapter) {
        if (!(originalBlock.getBlockData() instanceof Brushable brushable)) {
            return;
        }
        if (adapter == null) {
            return;
        }

        int dustedStage = brushable.getDusted();
        int maxDusted = brushable.getMaximumDusted();

        // Both of these fire on every dust packet of a block nobody is searching, which is most of
        // them: the adapters of a scene stay registered while it is open.
        Optional<Investigation<?, ?>> investigationOpt = this.resolveRelatedInvestigation(adapter);
        if (investigationOpt.isEmpty()) {
            return;
        }
        var relatedInvestigation = investigationOpt.get();

        Optional<Player> playerOpt = this.resolveActiveBrusher(relatedInvestigation);
        if (playerOpt.isEmpty()) {
            return;
        }
        var player = playerOpt.get();

        packetBrushableManagerImp.setProgress(originalBlock, dustedStage);

        if (dustedStage > 0 && dustedStage < maxDusted) {
            this.fireBrushProgress(adapter, player);
        }

        if (dustedStage >= maxDusted && !adapter.isRevealed()) {
            this.fireReveal(originalBlock, adapter, player);
        }
    }

    /**
     * Finds the investigation whose MurderCrimeScene actually owns this brushable adapter.
     */
    private @NotNull Optional<Investigation<?, ?>> resolveRelatedInvestigation(
            @NotNull PacketBrushableAdapter adapter
    ) {
        return plugin.getInvestigationManager().getInvestigations()
                .stream()
                .filter(inv -> inv.getCrimeScene()
                        .filter(MurderCrimeScene.class::isInstance)
                        .map(MurderCrimeScene.class::cast)
                        .map(scene -> scene.isBrushable(adapter))
                        .orElse(false))
                .findFirst();
    }

    /**
     * Finds the player currently running the clue-capture minigame for this investigation.
     */
    private @NotNull Optional<Player> resolveActiveBrusher(@NotNull Investigation<?, ?> relatedInvestigation) {
        return plugin.getMinigameManager().getAllMinigames().stream()
                .filter(MurderClueCaptureMinigame.class::isInstance)
                .map(MurderClueCaptureMinigame.class::cast)
                .filter(minigame -> minigame.getInvestigation().equals(relatedInvestigation))
                .map(MurderClueCaptureMinigame::getPlayer)
                .findFirst();
    }

    private void fireBrushProgress(@NotNull PacketBrushableAdapter adapter, @NotNull Player player) {
        Optional<Clue<?>> clueOpt = adapter.getClue();
        Optional<Investigation<?, ?>> investigationOpt = adapter.getInvestigation();

        if (clueOpt.isEmpty() || investigationOpt.isEmpty()) {
            return;
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                ClueBrushEvent brushEvent = new ClueBrushEvent(player, clueOpt.get(), investigationOpt.get());
                Bukkit.getPluginManager().callEvent(brushEvent);
            }
        }.runTask(plugin);
    }

    private void fireReveal(@NotNull Block originalBlock, @NotNull PacketBrushableAdapter adapter, @NotNull Player player) {
        Optional<Clue<?>> clueOpt = adapter.getClue();
        if (clueOpt.isEmpty()) {
            return;
        }

        adapter.setRevealed(true);

        new BukkitRunnable() {
            @Override
            public void run() {
                BrushableClueRevealEvent revealEvent = new BrushableClueRevealEvent(
                        player,
                        adapter,
                        originalBlock.getLocation()
                );

                revealEvent.callEvent();

                dropClueItem(adapter, originalBlock.getLocation());
                packetBrushableManagerImp.removeAdapter(originalBlock.getLocation());
            }
        }.runTask(plugin);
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
        }
    }
}