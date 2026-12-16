package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/adjust-sentence-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record AdjustSentenceMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-minimessage") @Required @NotNull String infoMiniMessage,
        @Setting("adjustment-input-label") @Required @NotNull String adjustmentInputLabel,
        @Setting("add-label") @Required @NotNull String addLabel,
        @Setting("reduce-label") @Required @NotNull String reduceLabel,
        @Setting("set-label") @Required @NotNull String setLabel,
        @Setting("duration-input-label") @Required @NotNull String durationInputLabel,
        @Setting("duration-input-max-length") int durationInputMaxLength,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("duration-refused-status") @Required @NotNull String durationRefusedStatus,
        @Setting("adjusted-status") @Required @NotNull String adjustedStatus,
        @Setting("ended-status") @Required @NotNull String endedStatus,
        @Setting("not-serving-status") @Required @NotNull String notServingStatus,
        @Setting("failed-status") @Required @NotNull String failedStatus
) implements ScreenSettings {

    /** The shortest a text box may be: long enough for a length of time such as 12h30m. */
    public static final int MIN_INPUT_MAX_LENGTH = 16;

    public AdjustSentenceMenuSettings {
        durationInputMaxLength = Math.max(MIN_INPUT_MAX_LENGTH, durationInputMaxLength);
    }
}
