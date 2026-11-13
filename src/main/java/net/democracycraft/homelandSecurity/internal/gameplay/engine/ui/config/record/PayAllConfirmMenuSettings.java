package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/pay-all-confirm-menu.yml}, as Configurate
 * reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PayAllConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("covers-all-minimessage") String coversAllMiniMessage,
        @Setting("covers-part-minimessage") String coversPartMiniMessage,
        @Setting("covers-none-minimessage") String coversNoneMiniMessage,
        @Setting("confirm-label") String confirmLabel,
        @Setting("paid-status-minimessage") String paidStatusMiniMessage,
        @Setting("paid-in-full-status-minimessage") String paidInFullStatusMiniMessage,
        @Setting("nothing-taken-status-minimessage") String nothingTakenStatusMiniMessage,
        @Setting("unavailable-status-minimessage") String unavailableStatusMiniMessage,
        @Setting("nothing-owed-status-minimessage") String nothingOwedStatusMiniMessage
) implements ScreenSettings {
}
