package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-entry-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedEntryMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("entry-detail-case-minimessage") String entryDetailCaseMiniMessage,
        @Setting("entry-detail-no-case-minimessage") String entryDetailNoCaseMiniMessage,
        @Setting("audit-label") String auditLabel,
        @Setting("void-label") String voidLabel,
        @Setting("delete-label") String deleteLabel,
        @Setting("unknown-case-text") String unknownCaseText,
        @Setting("none-text") String noneText,
        @Setting("no-reason-text") String noReasonText,
        @Setting("status-outstanding-minimessage") String statusOutstandingMiniMessage,
        @Setting("status-served-minimessage") String statusServedMiniMessage,
        @Setting("status-removed-minimessage") String statusRemovedMiniMessage,
        @Setting("status-cleared-minimessage") String statusClearedMiniMessage
) implements ScreenSettings {
}
