package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/processing-list-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ProcessingRoomListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-area-alone") String titleAreaAlone,
        @Setting("title-subject") String titleSubject,
        @Setting("room-row-label") String roomRowLabel,
        @Setting("distance-text") String distanceText,
        @Setting("distance-unknown-text") String distanceUnknownText,
        @Setting("no-rooms-minimessage") String noRoomsMiniMessage
) implements ScreenSettings {

    public ProcessingRoomListMenuSettings {
        distanceText = MiniMessageUtil.valueOr(distanceText, "");
        distanceUnknownText = MiniMessageUtil.valueOr(distanceUnknownText, "");
    }

    /**
     * How far away a room is, as a row shows it: whole blocks, or the unknown text when the room
     * cannot be reached.
     *
     * @param blocks the horizontal distance in blocks; infinite or NaN when it cannot be measured
     */
    public String distance(double blocks) {
        if (!Double.isFinite(blocks)) {
            return distanceUnknownText;
        }
        return distanceText.replace("%blocks%", String.valueOf(Math.round(blocks)));
    }
}
