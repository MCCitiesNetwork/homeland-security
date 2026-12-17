package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;

/**
 * The settings in {@code game-config/menu-config/jail/jail-confirm-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record JailConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("summary-text") @Required @NotNull String summaryText,
        @Setting("send-button-label") @Required @NotNull String sendButtonLabel,
        @Setting("fugitive-return-minimessage") @Required @NotNull String fugitiveReturnMiniMessage,
        @Setting("jailing-reason-input-max-length") int jailingReasonInputMaxLength,
        @Setting("jailing-reason-input-max-lines") int jailingReasonInputMaxLines,
        @Setting("jailing-reason-input-max-height") int jailingReasonInputMaxHeight,
        @Setting("reason-input-label") @Required @NotNull String reasonInputLabel,
        @Setting("time-input-label") @Required @NotNull String timeInputLabel,
        @Setting("time-input-capped-label") @Required @NotNull String timeInputCappedLabel,
        @Setting("time-refused-result") @Required @NotNull String timeRefusedResult,
        @Setting("sentenced-in-absentia-result") @Required @NotNull String sentencedInAbsentiaResult,
        @Setting("jail-failed-text") @Required @NotNull String jailFailedText,
        @Setting("auto-reason") @Required @NotNull String autoReason,
        @Setting("wanted-reasons-separator") @Required @NotNull String wantedReasonsSeparator,
        @Setting("wanted-reasons-empty") @Required @NotNull String wantedReasonsEmpty,
        @Setting("minutes-per-wanted-point") int minutesPerWantedPoint
) implements ScreenSettings {

    /** Used when the reason length is not positive. */
    public static final int DEFAULT_REASON_MAX_LENGTH = 1200;

    /** Used when the reason box's lines or height are not positive. */
    public static final int DEFAULT_REASON_MAX_LINES = 32;
    public static final int DEFAULT_REASON_MAX_HEIGHT = 85;

    /**
     * What a blank separator or empty text reads as. The joined reasons are stored in a jailing's
     * reason and split again by this separator when a case is erased, so the separator is never blank.
     */
    public static final @NotNull String DEFAULT_REASONS_SEPARATOR = ", ";
    public static final @NotNull String DEFAULT_REASONS_EMPTY = "no outstanding reports";

    /**
     * Floors what the box needs to be usable: Paper refuses a text box whose starting value is longer
     * than its maximum, so the length is never zero.
     */
    public JailConfirmMenuSettings {
        jailingReasonInputMaxLength = jailingReasonInputMaxLength > 0 ? jailingReasonInputMaxLength : DEFAULT_REASON_MAX_LENGTH;
        jailingReasonInputMaxLines = jailingReasonInputMaxLines > 0 ? jailingReasonInputMaxLines : DEFAULT_REASON_MAX_LINES;
        jailingReasonInputMaxHeight = jailingReasonInputMaxHeight > 0 ? jailingReasonInputMaxHeight : DEFAULT_REASON_MAX_HEIGHT;
        wantedReasonsSeparator = MiniMessageUtil.valueOr(wantedReasonsSeparator, DEFAULT_REASONS_SEPARATOR);
        wantedReasonsEmpty = MiniMessageUtil.valueOr(wantedReasonsEmpty, DEFAULT_REASONS_EMPTY);
    }

    /**
     * The outstanding reasons as {@code %wanted_reasons%} reads them.
     *
     * @param reasons the outstanding reasons, oldest first
     * @return the joined reasons, or the configured empty text when there are none
     */
    public @NotNull String formatWantedReasons(@NotNull List<String> reasons) {
        return reasons.isEmpty() ? wantedReasonsEmpty : String.join(wantedReasonsSeparator, reasons);
    }
}
