package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public abstract class BrushableAdapterImp implements BrushableAdapter {

    protected final Location location;
    protected final Block original;
    protected final BlockData snapshot;
    protected ItemStack brushItem;

    public BrushableAdapterImp(@NotNull Location location, @NotNull ItemStack item) {
        this.location = location.clone();
        this.brushItem = item;
        this.original = location.getBlock();
        this.snapshot = original.getBlockData().clone();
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
    public void setBrushItem(ItemStack item) {
        this.brushItem = item;
    }
}

