package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.BrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public abstract class BrushableAdapterImp implements BrushableAdapter {

    protected final @NotNull Location location;
    protected final @NotNull Block original;
    protected final @NotNull BlockData snapshot;
    protected @NotNull ItemStack brushItem;
    protected final @NotNull ItemStack originalItem;
    protected @NotNull ItemDisplay itemDisplay;

    /**
     * Whether the suspicious sand is in the world right now: set by apply, cleared by restore. Only
     * a placed clue has anything to put back, and writing the saved block over a spot that was never
     * dug, or was already restored, stomps whatever a player built there since.
     */
    protected boolean applied;

    protected final @NotNull InvestigationHost plugin;
    public BrushableAdapterImp(
            @NotNull Location location,
            @NotNull ItemStack item,
            @NotNull ItemStack originalItem,
            @NotNull InvestigationHost plugin
    ) {
        this.originalItem = originalItem;
        this.location = location.clone();
        this.brushItem = item;
        this.original = location.getBlock();
        this.plugin = plugin;
        this.snapshot = original.getBlockData().clone();
        this.itemDisplay = getBrushableDisplay(location);
    }

    @Override
    public @NotNull Location location() {
        return location.clone();
    }

    @Override
    public @NotNull ItemStack item() {
        return brushItem;
    }

    @Override
    public void restore() {
        itemDisplay.remove();
        if (applied) {
            original.setBlockData(snapshot, false);
            applied = false;
        }
        // Every restore path converges here - dispose, removal, reveal, shutdown - so
        // this is the one place the crash journal forgets the block.
        plugin.brushableRestoreJournal().remove(location);
    }

    @Override
    public @NotNull BlockData originalBlockData() {
        return snapshot.clone();
    }

    @Override
    public void setBrushItem(@NotNull ItemStack item) {
        this.brushItem = item;
        respawnDisplay();
    }

    @Override
    public void showDisplay(@NotNull Player player) {
        if (plugin.plugin().isEnabled()) {
            // isValid() first: a removed display keeps reporting its item stack, so checking only
            // the stack would hand the player an entity that no longer exists and show nothing.
            if(!itemDisplay.isValid() || itemDisplay.getItemStack().isEmpty()){
                respawnDisplay();
            }
            player.showEntity(plugin.plugin(), itemDisplay);
        }else{
            StyledLog.warn(plugin.plugin().getLogger(), "Brushables", "Plugin is not enabled, cannot show brushable display to player: " + player.getName());
        }
    }

    protected void respawnDisplay() {
        itemDisplay.remove();
        itemDisplay = getBrushableDisplay(location);
    }

    @Override
    public void showHint(@NotNull Player player) {
        var finalHintLocation = location.clone().add(0,1.2,0).toCenterLocation();

        player.spawnParticle(
                Particle.GLOW,
                finalHintLocation,
                20,
                0.5,
                -0.2,
                0.5,
                0
        );
    }

    @Override
    public void hideDisplay(@NotNull Player player) {
        if (plugin.plugin().isEnabled()) {
            player.hideEntity(plugin.plugin(), itemDisplay);
        }else{
            StyledLog.warn(plugin.plugin().getLogger(), "Brushables", "Plugin is not enabled, cannot hide brushable display from player: " + player.getName());
        }
    }

    @Contract("_ -> new")
    @Override
    public final @NotNull ItemDisplay getBrushableDisplay(@NotNull Location location) {

        Location finalLocation = location.clone().toCenterLocation();

        finalLocation.setRotation(0,0);

        finalLocation.add(0,0.5,0);

        World world = location.getWorld();
        // Read now, not held: a display is respawned for a viewer long after the adapter was built.
        BrushableAdapterSettings config = plugin.brushableAdapterConfig();

        ItemDisplay itemDisplay = world.spawn(
                finalLocation,
                ItemDisplay.class
        );

        // displays the original item no the brushable clue, the brushable will still drop the brushable clue item when brushed
        itemDisplay.setItemStack(originalItem.clone());

        itemDisplay.setVisibleByDefault(false);

        itemDisplay.setPersistent(false);

        itemDisplay.setGlowing(true);

        itemDisplay.setGlowColorOverride(Color.fromRGB(
                config.redGlowColor(),
                config.greenGlowColor(),
                config.blueGlowColor())
        );

        Transformation transformation = itemDisplay.getTransformation();

        transformation.getScale().add(
                config.transformScaleX(),
                config.transformScaleY(),
                config.transformScaleZ()
        );

        itemDisplay.setTransformation(transformation);

        itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);

        BrushableDisplayAnimator animator = new BrushableDisplayAnimator(plugin.plugin(), itemDisplay);

        animator.startAnimation();

        return itemDisplay;
    }
}

