package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/processing-list-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ProcessingRoomListMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-area-alone") @Required @NotNull String titleAreaAlone,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("room-row-label") @Required @NotNull String roomRowLabel,
        @Setting("distance-entry") @Required @NotNull String distanceEntry,
        @Setting("distance-unknown-text") @Required @NotNull String distanceUnknownText,
        @Setting("no-rooms-minimessage") @Required @NotNull String noRoomsMiniMessage
) implements ScreenSettings {

    public ProcessingRoomListMenuSettings {
        distanceEntry = MiniMessageUtil.valueOr(distanceEntry, "");
        distanceUnknownText = MiniMessageUtil.valueOr(distanceUnknownText, "");
    }

    /**
     * How far away a room is, as a row shows it: whole blocks, or the unknown text when the room
     * cannot be reached.
     *
     * @param blocks the horizontal distance in blocks; infinite or NaN when it cannot be measured
     */
    public @NotNull String distance(double blocks) {
        if (!Double.isFinite(blocks)) {
            return distanceUnknownText;
        }
        String rounded = String.valueOf(Math.round(blocks));
        // Plain text, so the s of the plural is put in here: "1 block", "12 blocks".
        return distanceEntry.replace("%blocks_s%", MiniMessageUtil.pluralOf(rounded)).replace("%blocks%", rounded);
    }
}
