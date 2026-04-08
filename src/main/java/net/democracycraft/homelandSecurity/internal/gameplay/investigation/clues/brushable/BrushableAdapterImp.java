package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import net.democracycraft.homelandSecurity.internal.data.config.game.BrushableAdapterConfig;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public abstract class BrushableAdapterImp implements BrushableAdapter {

    protected final Location location;
    protected final Block original;
    protected final BlockData snapshot;
    protected ItemStack brushItem;
    protected final ItemStack originalItem;
    protected ItemDisplay itemDisplay;
    protected BrushableAdapterConfig config;

    public BrushableAdapterImp(
            @NotNull Location location,
            @NotNull ItemStack item,
            @NotNull ItemStack originalItem,
            @NotNull BrushableAdapterConfig config
    ) {
        this.originalItem = originalItem;
        this.location = location.clone();
        this.brushItem = item;
        this.original = location.getBlock();
        this.snapshot = original.getBlockData().clone();
        this.config = config;
        itemDisplay = getBrushableDisplay(location);
    }

    @Override
    public @NonNull Location location() {
        return location.clone();
    }

    @Override
    public @NonNull ItemStack getItem() {
        return brushItem;
    }

    @Override
    public void restore() {
        original.setType(snapshot.getMaterial(), false);
    }

    @Override
    public void setBrushItem(@NonNull ItemStack item) {
        this.brushItem = item;
    }

    @Override
    public void showDisplay(@NonNull Player player) {
        player.showEntity(HomelandSecurity.getInstance(), itemDisplay);
    }

    @Override
    public void showHint(@NonNull Player player) {
        player.spawnParticle(
                Particle.GLOW,
                // use the display as anchor for the particle effect (its already on top of the block)
                itemDisplay.getLocation().clone().toCenterLocation(),
                15,
                0.5,
                -0.2,
                0.5,
                0
        );
    }

    @Override
    public void hideDisplay(@NotNull Player player) {
        player.hideEntity(HomelandSecurity.getInstance(), itemDisplay);
    }

    @Contract("_ -> new")
    @Override
    public @NotNull ItemDisplay getBrushableDisplay(@NotNull Location location) {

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

        itemDisplay.setGlowing(true);

        itemDisplay.setGlowColorOverride(Color.fromRGB(
                config.getRedGlowColor(),
                config.getGreenGlowColor(),
                config.getBlueGlowColor())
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

        BukkitTask animationTask = animator.startAnimation();

        return itemDisplay;
    }
}

