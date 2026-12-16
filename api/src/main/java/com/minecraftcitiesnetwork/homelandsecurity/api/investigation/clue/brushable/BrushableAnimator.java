package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable;

import org.bukkit.block.BlockFace;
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

    /**
     * Which face of the block is being brushed. The item comes out of that face, as vanilla draws
     * it. Takes effect from the next {@link #spawn()}; a display already out keeps its face, the way
     * vanilla keeps the first face brushed until the block settles back.
     *
     * @param face the face the brushing player is aiming at
     */
    void setBrushedFace(@NotNull BlockFace face);

    @NotNull Optional<ItemDisplay> itemDisplay();

    void setItem(@NotNull ItemStack item);

    float stage();

}
