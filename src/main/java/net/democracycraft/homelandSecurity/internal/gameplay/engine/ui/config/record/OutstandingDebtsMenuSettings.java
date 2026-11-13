package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/outstanding-debts-menu.yml}, as Configurate
 * reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record OutstandingDebtsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("none-minimessage") String noneMiniMessage,
        @Setting("no-matches-minimessage") String noMatchesMiniMessage,
        @Setting("row-minimessage") String rowMiniMessage,
        @Setting("in-progress-marker") String inProgressMarker,
        @Setting("unnamed-government-text") String unnamedGovernmentText,
        @Setting("find-input-label") String findInputLabel,
        @Setting("government-input-label") String governmentInputLabel,
        @Setting("all-governments-label") String allGovernmentsLabel,
        @Setting("sort-input-label") String sortInputLabel,
        @Setting("sort-largest-label") String sortLargestLabel,
        @Setting("sort-oldest-label") String sortOldestLabel,
        @Setting("sort-in-progress-label") String sortInProgressLabel,
        @Setting("gone-status-minimessage") String goneStatusMiniMessage
) implements ScreenSettings {
}
