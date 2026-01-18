package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import org.bukkit.Color;
import org.bukkit.Location;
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
    protected ItemDisplay itemDisplay;

    public BrushableAdapterImp(@NotNull Location location, @NotNull ItemStack item) {
        this.location = location.clone();
        this.brushItem = item;
        this.original = location.getBlock();
        this.snapshot = original.getBlockData().clone();
        itemDisplay = getBrushableDisplay(location);
    }

    @Override
    public Location location() {
        return location.clone();
    }

    @Override
    public ItemStack getItem() {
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

        ItemDisplay itemDisplay = world.spawn(finalLocation, ItemDisplay.class);

        itemDisplay.setItemStack(getItem());

        itemDisplay.setVisibleByDefault(false);

        itemDisplay.setGlowing(true);

        itemDisplay.setGlowColorOverride(Color.fromRGB(246, 255, 102)); // TODO make configurable and by clue type

        Transformation transformation = itemDisplay.getTransformation();

        transformation.getScale().add(-0.5f,-0.5f,-0.5f);

        itemDisplay.setTransformation(transformation);

        itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);

        BrushableDisplayAnimator animator = new BrushableDisplayAnimator(itemDisplay);

        BukkitTask animationTask = animator.startAnimation();

        return itemDisplay;
    }
}

