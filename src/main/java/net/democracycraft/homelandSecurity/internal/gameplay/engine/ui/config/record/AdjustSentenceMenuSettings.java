package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/adjust-sentence-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record AdjustSentenceMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("adjustment-input-label") String adjustmentInputLabel,
        @Setting("add-label") String addLabel,
        @Setting("reduce-label") String reduceLabel,
        @Setting("set-label") String setLabel,
        @Setting("duration-input-label") String durationInputLabel,
        @Setting("duration-input-max-length") int durationInputMaxLength,
        @Setting("confirm-label") String confirmLabel,
        @Setting("duration-refused-status") String durationRefusedStatus,
        @Setting("adjusted-status") String adjustedStatus,
        @Setting("ended-status") String endedStatus,
        @Setting("not-serving-status") String notServingStatus,
        @Setting("failed-status") String failedStatus
) implements ScreenSettings {

    /** The shortest a text box may be: long enough for a length of time such as 12h30m. */
    public static final int MIN_INPUT_MAX_LENGTH = 16;

    public AdjustSentenceMenuSettings {
        durationInputMaxLength = Math.max(MIN_INPUT_MAX_LENGTH, durationInputMaxLength);
    }
}
