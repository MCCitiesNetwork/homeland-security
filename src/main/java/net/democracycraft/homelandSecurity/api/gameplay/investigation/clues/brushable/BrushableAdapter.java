package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public interface BrushableAdapter {

    @NotNull Location location();

    void apply(@NotNull HomelandSecurity api, @NotNull Player ... players);

    void restore();

    /**
     * The block data this adapter's location held before the brushable overwrote it - what
     * {@link #restore()} puts back.
     *
     * @return a copy of the original block data
     */
    @NotNull BlockData getOriginalBlockData();

    @NotNull ItemStack getItem();

    void setBrushItem(@NotNull ItemStack item);

    void showDisplay(@NotNull Player player);

    void showHint(@NotNull Player player);

    void hideDisplay(@NotNull Player player);

    @NotNull ItemDisplay getBrushableDisplay(@NotNull Location location);
}
