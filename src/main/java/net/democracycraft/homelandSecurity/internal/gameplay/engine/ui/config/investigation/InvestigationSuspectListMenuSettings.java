package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-suspect-list-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record InvestigationSuspectListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("investigation-name-minimessage") String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") String investigationStatusMiniMessage,
        @Setting("suspect-item-button-minimessage") String suspectItemButtonMiniMessage,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("no-suspects-minimessage") String noSuspectsMiniMessage,
        @Setting("suspect-head-display-width") int suspectHeadDisplayWidth,
        @Setting("suspect-head-display-height") int suspectHeadDisplayHeight
) implements ScreenSettings {

    private static final int DEFAULT_HEAD_SIZE = 20;

    public InvestigationSuspectListMenuSettings {
        suspectHeadDisplayWidth = headSize(suspectHeadDisplayWidth);
        suspectHeadDisplayHeight = headSize(suspectHeadDisplayHeight);
    }

    private static int headSize(int configured) {
        return configured >= 1 && configured <= 256 ? configured : DEFAULT_HEAD_SIZE;
    }
}
