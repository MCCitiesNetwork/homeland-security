package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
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
    @Contract("_, _ -> new")
    static PacketBrushableAdapter of(Location location, ItemStack item){
        return new PacketBrushableAdapterImp(location, item);
    }
}
