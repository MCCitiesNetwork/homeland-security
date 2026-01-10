package net.democracycraft.homelandSecurity.internal.gameplay.scene.border;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerInitializeWorldBorder;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

public class SceneBorder {

    private final BoundingBox boundingBox;

    private final double borderDiameter;

    private final HomelandSecurityApi api;

    public SceneBorder(@NotNull BoundingBox boundingBox, HomelandSecurityApi api) {
        this.boundingBox = boundingBox;
        this.api = api;
        this.borderDiameter = boundingBox.getWidthX() * boundingBox.getWidthZ();
    }


    public void showToPlayer(Player player) {
        WrapperPlayServerInitializeWorldBorder borderPacket = getPacket();

        api.getPacketEventsAPI().getPlayerManager().sendPacket(player, borderPacket);
    }

    private @NotNull WrapperPlayServerInitializeWorldBorder getPacket() {
        return new WrapperPlayServerInitializeWorldBorder(
                boundingBox.getCenterX(),
                boundingBox.getCenterZ(),
                borderDiameter,
                borderDiameter,
                0,
                100,
                0,
                Integer.MAX_VALUE // red color for the border
        );
    }
}
