package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-list-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("online-subject") String onlineSubject,
        @Setting("offline-subject") String offlineSubject,
        @Setting("all-subject") String allSubject,
        @Setting("online-label") String onlineLabel,
        @Setting("offline-label") String offlineLabel,
        @Setting("all-label") String allLabel,
        @Setting("nothing-minimessage") String nothingMiniMessage,
        @Setting("wanted-entry-minimessage") String wantedEntryMiniMessage,
        @Setting("no-wanted-minimessage") String noWantedMiniMessage,
        @Setting("charges-header-minimessage") String chargesHeaderMiniMessage,
        @Setting("charges-line-minimessage") String chargesLineMiniMessage,
        @Setting("charges-empty-minimessage") String chargesEmptyMiniMessage,
        @Setting("charges-more-minimessage") String chargesMoreMiniMessage,
        @Setting("charges-max-lines") int chargesMaxLines
) implements ScreenSettings {

    /** Used when {@code charges-max-lines} is 0 or less. */
    public static final int DEFAULT_CHARGES_MAX_LINES = 8;

    public WantedListMenuSettings {
        chargesMaxLines = chargesMaxLines > 0 ? chargesMaxLines : DEFAULT_CHARGES_MAX_LINES;
    }
}
