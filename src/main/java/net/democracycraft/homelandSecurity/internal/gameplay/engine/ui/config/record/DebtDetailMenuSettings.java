package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/debt-detail-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record DebtDetailMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("detail-minimessage") String detailMiniMessage,
        @Setting("no-payment-text") String noPaymentText,
        @Setting("no-reason-text") String noReasonText,
        @Setting("jailing-label") String jailingLabel,
        @Setting("open-file-label") String openFileLabel
) implements ScreenSettings {
}
