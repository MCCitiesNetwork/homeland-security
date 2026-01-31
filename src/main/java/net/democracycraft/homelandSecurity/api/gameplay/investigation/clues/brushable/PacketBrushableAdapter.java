package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import net.democracycraft.homelandSecurity.internal.data.config.game.BrushableAdapterConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.PacketBrushableAdapterImp;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public interface PacketBrushableAdapter extends BrushableAdapter {

    void setBrushItem(@NonNull ItemStack item);

    @NotNull Location getLocation();

    @NotNull WrapperPlayServerBlockChange getBlockChangePacket();

    @NotNull BrushableAnimator getAnimator();

    @NotNull
    @Contract("_, _, _ -> new")
    static PacketBrushableAdapter of(@NotNull Location location,@NotNull ItemStack item, @NotNull BrushableAdapterConfig config){
        return new PacketBrushableAdapterImp(location, item, config);
    }
}
