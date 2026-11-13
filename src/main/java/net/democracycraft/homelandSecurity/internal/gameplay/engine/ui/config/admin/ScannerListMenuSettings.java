package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/scanner-list-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ScannerListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("empty-minimessage") String emptyMiniMessage,
        @Setting("row-label") String rowLabel,
        @Setting("add-label") String addLabel,
        @Setting("look-at-block-status") String lookAtBlockStatus,
        @Setting("already-there-status") String alreadyThereStatus,
        @Setting("added-status") String addedStatus
) implements ScreenSettings {
}
