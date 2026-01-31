package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public interface BrushableAnimator {

    void remove();

    void setStage(int stage);

    @NotNull ItemDisplay getItemDisplay();

    void setItem(ItemStack item);

    float getStage();

}
