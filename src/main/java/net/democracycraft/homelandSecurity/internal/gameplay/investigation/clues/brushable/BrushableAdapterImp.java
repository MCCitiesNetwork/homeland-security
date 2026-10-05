package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import net.democracycraft.homelandSecurity.internal.data.config.game.BrushableAdapterConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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

    protected final Location location;
    protected final Block original;
    protected final BlockData snapshot;
    protected ItemStack brushItem;
    protected final ItemStack originalItem;
    protected ItemDisplay itemDisplay;
    protected BrushableAdapterConfig config;

    /**
     * Whether the suspicious sand is in the world right now: set by apply, cleared by restore. Only
     * a placed clue has anything to put back, and writing the saved block over a spot that was never
     * dug, or was already restored, stomps whatever a player built there since.
     */
    protected boolean applied;

    protected final HomelandSecurity plugin;

    public BrushableAdapterImp(
            @NotNull Location location,
            @NotNull ItemStack item,
            @NotNull ItemStack originalItem,
            @NotNull BrushableAdapterConfig config,
            @NotNull HomelandSecurity plugin
    ) {
        this.originalItem = originalItem;
        this.location = location.clone();
        this.brushItem = item;
        this.original = location.getBlock();
        this.plugin = plugin;
        this.snapshot = original.getBlockData().clone();
        this.config = config;
        this.itemDisplay = getBrushableDisplay(location);
    }

    @Override
    public @NotNull Location location() {
        return location.clone();
    }

    @Override
    public @NotNull ItemStack getItem() {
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
        plugin.getBrushableRestoreJournal().remove(location);
    }

    @Override
    public @NotNull BlockData getOriginalBlockData() {
        return snapshot.clone();
    }

    @Override
    public void setBrushItem(@NotNull ItemStack item) {
        this.brushItem = item;
        respawnDisplay();
    }

    @Override
    public void showDisplay(@NotNull Player player) {
        if (plugin.isEnabled()) {
            // isValid() first: a removed display keeps reporting its item stack, so checking only
            // the stack would hand the player an entity that no longer exists and show nothing.
            if(!itemDisplay.isValid() || itemDisplay.getItemStack().isEmpty()){
                respawnDisplay();
            }
            player.showEntity(plugin, itemDisplay);
        }else{
            plugin.getComponentLogger()
                    .warn(Component.text("Plugin is not enabled, cannot show brushable display to player: " + player.getName(), NamedTextColor.YELLOW));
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
        if (plugin.isEnabled()) {
            player.hideEntity(plugin, itemDisplay);
        }else{
            plugin.getComponentLogger()
                    .warn(Component.text("Plugin is not enabled, cannot hide brushable display from player: " + player.getName(), NamedTextColor.YELLOW));
        }
    }

    @Contract("_ -> new")
    @Override
    public final @NotNull ItemDisplay getBrushableDisplay(@NotNull Location location) {

        Location finalLocation = location.clone().toCenterLocation();

        finalLocation.setRotation(0,0);

        finalLocation.add(0,0.5,0);

        World world = location.getWorld();

        ItemDisplay itemDisplay = world.spawn(
                finalLocation,
                ItemDisplay.class
        );

        itemDisplay.setItemStack(originalItem.clone()); // displays the original item no the brushable clue, the brushable will still drop the brushable clue item when brushed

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
                config.getTransformScaleX(),
                config.getTransformScaleY(),
                config.getTransformScaleZ()
        );

        itemDisplay.setTransformation(transformation);

        itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);

        BrushableDisplayAnimator animator = new BrushableDisplayAnimator(itemDisplay);

        animator.startAnimation();

        return itemDisplay;
    }
}

