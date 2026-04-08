package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public interface BrushableAnimator {

    /**
     * Spawns the animator ItemDisplay entity in the world.
     * Should only be called when brushing starts.
     */
    void spawn();

    /**
     * Removes the animator ItemDisplay entity from the world.
     */
    void remove();

    /**
     * Checks if the animator is currently spawned.
     * @return true if the ItemDisplay exists in the world
     */
    boolean isSpawned();

    void setStage(int stage);

    @NotNull Optional<ItemDisplay> getItemDisplay();

    void setItem(ItemStack item);

    float getStage();

}
