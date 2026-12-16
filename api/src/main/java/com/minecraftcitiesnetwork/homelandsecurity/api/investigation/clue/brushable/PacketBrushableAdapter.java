package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public interface PacketBrushableAdapter extends BrushableAdapter {

    void setBrushItem(@NotNull ItemStack item);

    @NotNull Location location();

    @NotNull WrapperPlayServerBlockChange blockChangePacket();

    @NotNull BrushableAnimator animator();

    /**
     * Gets the clue associated with this brushable adapter, if any.
     *
     * @return an Optional containing the clue, or empty if not associated with a clue
     */
    @NotNull Optional<Clue<?>> clue();

    /**
     * Gets the investigation associated with this brushable adapter, if any.
     *
     * @return an Optional containing the investigation, or empty if not associated with an investigation
     */
    @NotNull Optional<Investigation<?, ?>> investigation();

    /**
     * Checks if this adapter has been revealed (clue extracted).
     *
     * @return true if the clue hasn't been revealed/extracted
     */
    boolean isHidden();

    void refresh(@NotNull Player player);

    /**
     * Marks this adapter as revealed (clue extracted).
     */
    void setRevealed(boolean revealed);

    boolean isRevealed();

    /**
     * Discards this adapter's displays and builds an identical replacement at the given location,
     * snapshotting that block as the new original. Only valid while this adapter is unapplied and
     * unregistered: the world at the old location is left untouched.
     */
    @NotNull PacketBrushableAdapter rebuildAt(@NotNull Location location);
}
