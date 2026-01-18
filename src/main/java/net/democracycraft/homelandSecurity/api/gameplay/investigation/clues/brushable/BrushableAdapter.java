package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.PacketBrushableAdapterImp;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public interface BrushableAdapter {

    Location location();

    void apply();

    void restore();

    ItemStack getItem();

    void setBrushItem(@NotNull ItemStack item);

    void showDisplay(@NotNull Player player);

    void hideDisplay(@NotNull Player player);

    @NotNull ItemDisplay getBrushableDisplay(@NotNull Location location);

    @Contract("_, _ -> new")
    static @NonNull BrushableAdapter of(@NotNull Location location, @NotNull ItemStack item) {
        return new PacketBrushableAdapterImp(location, item);
    }
}
