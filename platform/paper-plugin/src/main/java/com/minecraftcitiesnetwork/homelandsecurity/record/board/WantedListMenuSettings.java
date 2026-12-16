package com.minecraftcitiesnetwork.homelandsecurity.record.board;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-list-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedListMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("online-subject") @Required @NotNull String onlineSubject,
        @Setting("offline-subject") @Required @NotNull String offlineSubject,
        @Setting("all-subject") @Required @NotNull String allSubject,
        @Setting("online-label") @Required @NotNull String onlineLabel,
        @Setting("offline-label") @Required @NotNull String offlineLabel,
        @Setting("all-label") @Required @NotNull String allLabel,
        @Setting("nothing-minimessage") @Required @NotNull String nothingMiniMessage,
        @Setting("wanted-entry-minimessage") @Required @NotNull String wantedEntryMiniMessage,
        @Setting("no-wanted-minimessage") @Required @NotNull String noWantedMiniMessage,
        @Setting("charges-header-minimessage") @Required @NotNull String chargesHeaderMiniMessage,
        @Setting("charges-line-minimessage") @Required @NotNull String chargesLineMiniMessage,
        @Setting("charges-empty-minimessage") @Required @NotNull String chargesEmptyMiniMessage,
        @Setting("charges-more-minimessage") @Required @NotNull String chargesMoreMiniMessage,
        @Setting("charges-max-lines") int chargesMaxLines
) implements ScreenSettings {

    /** Used when {@code charges-max-lines} is 0 or less. */
    public static final int DEFAULT_CHARGES_MAX_LINES = 8;

    public WantedListMenuSettings {
        chargesMaxLines = chargesMaxLines > 0 ? chargesMaxLines : DEFAULT_CHARGES_MAX_LINES;
    }
}
