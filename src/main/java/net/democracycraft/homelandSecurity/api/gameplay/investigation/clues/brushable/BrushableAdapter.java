package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

public interface BrushableAdapter {

    Location location();

    void apply();

    void restore();

    ItemStack getItem();

    void setBrushItem(ItemStack item);
}
