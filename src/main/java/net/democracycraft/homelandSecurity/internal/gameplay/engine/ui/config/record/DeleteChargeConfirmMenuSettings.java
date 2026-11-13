package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/delete-charge-confirm-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record DeleteChargeConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("fines-minimessage") String finesMiniMessage,
        @Setting("kept-jailing-minimessage") String keptJailingMiniMessage,
        @Setting("no-review-minimessage") String noReviewMiniMessage,
        @Setting("confirm-label") String confirmLabel,
        @Setting("deleted-status") String deletedStatus,
        @Setting("kept-jailing-status") String keptJailingStatus,
        @Setting("reason-not-found-status") String reasonNotFoundStatus,
        @Setting("not-on-record-status") String notOnRecordStatus
) implements ScreenSettings {
}
