package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.internal.data.config.game.BrushableAdapterConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.PacketBrushableAdapterImp;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

public interface PacketBrushableAdapter extends BrushableAdapter {

    void setBrushItem(@NonNull ItemStack item);

    @NotNull Location getLocation();

    @NotNull WrapperPlayServerBlockChange getBlockChangePacket();

    @NotNull BrushableAnimator getAnimator();

    /**
     * Gets the clue associated with this brushable adapter, if any.
     *
     * @return an Optional containing the clue, or empty if not associated with a clue
     */
    @NotNull Optional<Clue<?>> getClue();

    /**
     * Gets the investigation associated with this brushable adapter, if any.
     *
     * @return an Optional containing the investigation, or empty if not associated with an investigation
     */
    @NotNull Optional<Investigation<?, ?>> getInvestigation();

    /**
     * Checks if this adapter has been revealed (clue extracted).
     *
     * @return true if the clue hasn't been revealed/extracted
     */
    boolean isHidden();

    void refresh(@NotNull Player player, @NotNull HomelandSecurity plugin);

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

    @NotNull
    @Contract("_, _, _, _, _ -> new")
    static PacketBrushableAdapter of(@NotNull Location location, @NotNull ItemStack item, @NotNull ItemStack originalItem, @NotNull BrushableAdapterConfig config, @NotNull HomelandSecurity plugin) {
        return new PacketBrushableAdapterImp(location, item, originalItem, config, null, null, plugin);
    }

    @NotNull
    @Contract("_, _, _, _, _, _, _ -> new")
    static PacketBrushableAdapter of(
            @NotNull Location location,
            @NotNull ItemStack item,
            @NotNull ItemStack originalItem,
            @NotNull BrushableAdapterConfig config,
            @NotNull Clue<?> clue,
            @NotNull Investigation<?, ?> investigation,
            @NotNull HomelandSecurity plugin
    ) {
        return new PacketBrushableAdapterImp(location, item, originalItem, config, clue, investigation, plugin);
    }
}
