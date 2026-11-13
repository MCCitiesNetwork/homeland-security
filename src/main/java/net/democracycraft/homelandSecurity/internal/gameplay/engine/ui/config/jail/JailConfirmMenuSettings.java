package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;

/**
 * The settings in {@code game-config/menu-config/jail/jail-confirm-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record JailConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("summary-text") String summaryText,
        @Setting("send-button-label") String sendButtonLabel,
        @Setting("fugitive-return-minimessage") String fugitiveReturnMiniMessage,
        @Setting("jailing-reason-input-max-length") int jailingReasonInputMaxLength,
        @Setting("jailing-reason-input-max-lines") int jailingReasonInputMaxLines,
        @Setting("jailing-reason-input-max-height") int jailingReasonInputMaxHeight,
        @Setting("reason-input-label") String reasonInputLabel,
        @Setting("time-input-label") String timeInputLabel,
        @Setting("time-refused-text") String timeRefusedText,
        @Setting("target-offline-text") String targetOfflineText,
        @Setting("jail-failed-text") String jailFailedText,
        @Setting("auto-reason") String autoReason,
        @Setting("wanted-reasons-separator") String wantedReasonsSeparator,
        @Setting("wanted-reasons-empty") String wantedReasonsEmpty,
        @Setting("minutes-per-wanted-point") int minutesPerWantedPoint
) implements ScreenSettings {

    /** Used when the reason length is not positive. */
    public static final int DEFAULT_REASON_MAX_LENGTH = 1200;

    /** Used when the reason box's lines or height are not positive. */
    public static final int DEFAULT_REASON_MAX_LINES = 32;
    public static final int DEFAULT_REASON_MAX_HEIGHT = 85;

    private static final String DEFAULT_REASONS_SEPARATOR = ", ";
    private static final String DEFAULT_REASONS_EMPTY = "no outstanding reports";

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
    public String formatWantedReasons(List<String> reasons) {
        return reasons.isEmpty() ? wantedReasonsEmpty : String.join(wantedReasonsSeparator, reasons);
    }
}
