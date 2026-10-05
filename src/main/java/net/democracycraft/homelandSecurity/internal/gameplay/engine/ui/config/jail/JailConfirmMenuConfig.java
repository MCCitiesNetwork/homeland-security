package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JailConfirmMenuConfig implements DialogConfig {

    /** The lowest the jail time slider goes; a zero-length sentence would read as a pardon. */
    public static final int MINIMUM_TIME_AMOUNT = 1;

    /** Used when {@code time-amount-max} is absent or nonsense. */
    private static final int DEFAULT_TIME_AMOUNT_MAX = 200;

    /** Used when the configured reason length is missing or not positive. */
    private static final int DEFAULT_REASON_MAX_LENGTH = 1200;

    private final String menuTitleMiniMessage;

    private final String sendToJailButtonMiniMessage;

    private final int sendToJailButtonWidth;

    private final String cancelButtonMiniMessage;

    private final int cancelButtonWidth;

    private final String infoTextMiniMessage;

    private final int infoTextWidth;

    private final int jailingReasonInputMaxLength;

    private final int jailingReasonInputMaxLines;

    private final int jailingReasonInputMaxHeight;

    private final int jailingReasonInputWidth;

    private final String jailingReasonInputLabelMiniMessage;

    private final String timeAmountInputLabelMiniMessage;

    private final int timeAmountInputWidth;

    private final int timeAmountInputMaxLength;

    private final int timeAmountMax;

    private final String timeUnitInputLabelMiniMessage;

    private final int timeUnitInputWidth;

    private final String timeUnitSecondsLabelMiniMessage;

    private final String timeUnitMinutesLabelMiniMessage;

    private final String timeUnitHoursLabelMiniMessage;

    private final String timeUnitDaysLabelMiniMessage;

    private final String autoReason;

    private final String fugitiveReturnMiniMessage;

    private final int minutesPerWantedPoint;

    private final Map<String, String> placeholders;

    public JailConfirmMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String sendToJailButtonMiniMessage,
            @Range(from = 1, to = 1024) int sendToJailButtonWidth,
            @NotNull String cancelButtonMiniMessage,
            @Range(from = 1, to = 1024) int cancelButtonWidth,
            @NotNull String infoTextMiniMessage,
            @Range(from = 1, to = 1024) int infoTextWidth,
            @Range(from = 1, to = 1024) int jailingReasonInputWidth,
            @NotNull String jailingReasonInputLabelMiniMessage,
            @Positive int jailingReasonInputMaxLength,
            @Positive int jailingReasonInputMaxLines,
            @Positive int jailingReasonInputMaxHeight,
            @NotNull String timeAmountInputLabelMiniMessage,
            int timeAmountInputWidth,
            int timeAmountInputMaxLength,
            int timeAmountMax,
            @NotNull String timeUnitInputLabelMiniMessage,
            int timeUnitInputWidth,
            @NotNull String timeUnitSecondsLabelMiniMessage,
            @NotNull String timeUnitMinutesLabelMiniMessage,
            @NotNull String timeUnitHoursLabelMiniMessage,
            @NotNull String timeUnitDaysLabelMiniMessage,
            @NotNull String autoReason,
            int minutesPerWantedPoint
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.sendToJailButtonMiniMessage = sendToJailButtonMiniMessage;
        this.sendToJailButtonWidth = sendToJailButtonWidth;
        this.cancelButtonMiniMessage = cancelButtonMiniMessage;
        this.cancelButtonWidth = cancelButtonWidth;
        this.infoTextMiniMessage = infoTextMiniMessage;
        this.infoTextWidth = infoTextWidth;
        this.timeAmountInputLabelMiniMessage = timeAmountInputLabelMiniMessage;
        this.timeAmountInputWidth = timeAmountInputWidth;
        this.timeAmountInputMaxLength = timeAmountInputMaxLength;
        this.timeAmountMax = timeAmountMax;
        this.timeUnitInputLabelMiniMessage = timeUnitInputLabelMiniMessage;
        this.timeUnitInputWidth = timeUnitInputWidth;
        this.timeUnitSecondsLabelMiniMessage = timeUnitSecondsLabelMiniMessage;
        this.timeUnitMinutesLabelMiniMessage = timeUnitMinutesLabelMiniMessage;
        this.timeUnitHoursLabelMiniMessage = timeUnitHoursLabelMiniMessage;
        this.timeUnitDaysLabelMiniMessage = timeUnitDaysLabelMiniMessage;
        this.autoReason = autoReason;
        this.minutesPerWantedPoint = minutesPerWantedPoint;
        this.fugitiveReturnMiniMessage = "";
        this.placeholders = Map.of();
        this.jailingReasonInputLabelMiniMessage = jailingReasonInputLabelMiniMessage;
        this.jailingReasonInputWidth = jailingReasonInputWidth;
        this.jailingReasonInputMaxLength = jailingReasonInputMaxLength;
        this.jailingReasonInputMaxHeight = jailingReasonInputMaxHeight;
        this.jailingReasonInputMaxLines = jailingReasonInputMaxLines;
    }

    public JailConfirmMenuConfig(
            @NotNull JailConfirmMenuSettings settings,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = settings.menuTitleMiniMessage();
        this.sendToJailButtonMiniMessage = settings.sendToJailButtonMiniMessage();
        this.sendToJailButtonWidth = settings.sendToJailButtonWidth();
        this.cancelButtonMiniMessage = settings.cancelButtonMiniMessage();
        this.cancelButtonWidth = settings.cancelButtonWidth();
        this.infoTextMiniMessage = settings.infoTextMiniMessage();
        this.infoTextWidth = settings.infoTextWidth();
        this.fugitiveReturnMiniMessage = settings.fugitiveReturnMiniMessage();
        this.placeholders = placeholders;

        // Jailing reason input
        this.jailingReasonInputLabelMiniMessage = settings.jailingReasonInputLabelMiniMessage();
        this.jailingReasonInputWidth = settings.jailingReasonInputWidth();
        this.jailingReasonInputMaxLength = settings.jailingReasonInputMaxLength();
        this.jailingReasonInputMaxLines = settings.jailingReasonInputMaxLines();
        this.jailingReasonInputMaxHeight = settings.jailingReasonInputMaxHeight();

        // Time amount input
        this.timeAmountInputLabelMiniMessage = settings.timeAmountInputLabelMiniMessage();
        this.timeAmountInputWidth = settings.timeAmountInputWidth();
        this.timeAmountInputMaxLength = settings.timeAmountInputMaxLength();
        this.timeAmountMax = settings.timeAmountMax();

        // Time unit input
        this.timeUnitInputLabelMiniMessage = settings.timeUnitInputLabelMiniMessage();
        this.timeUnitInputWidth = settings.timeUnitInputWidth();
        this.timeUnitSecondsLabelMiniMessage = settings.timeUnitSecondsLabelMiniMessage();
        this.timeUnitMinutesLabelMiniMessage = settings.timeUnitMinutesLabelMiniMessage();
        this.timeUnitHoursLabelMiniMessage = settings.timeUnitHoursLabelMiniMessage();
        this.timeUnitDaysLabelMiniMessage = settings.timeUnitDaysLabelMiniMessage();

        // Auto-filled starting values
        this.autoReason = settings.autoReason();
        this.minutesPerWantedPoint = settings.minutesPerWantedPoint();
    }

    /**
     * Renders the outstanding reasons into the string {@code %wanted_reasons%} resolves to.
     * <p>
     * Static, and reads its formatting straight off the generated config, because the result has to
     * exist <em>before</em> a {@link JailConfirmMenuConfig} can be built: it is one of the
     * placeholders the instance is constructed with.
     *
     * @param generated the loaded config, source of the separator and the empty text
     * @param reasons   the outstanding reasons, oldest first
     * @return the joined reasons, or the configured empty text when there are none
     */
    public static @NotNull String formatWantedReasons(
            @NotNull JailConfirmMenuSettings settings,
            @NotNull List<String> reasons
    ) {
        if (reasons.isEmpty()) {
            String empty = settings.wantedReasonsEmpty();
            return empty == null || empty.isBlank() ? "no outstanding reports" : empty;
        }

        String separator = settings.wantedReasonsSeparator();
        return String.join(separator == null || separator.isBlank() ? ", " : separator, reasons);
    }

    /**
     * The reason the box starts filled with, already resolved.
     * <p>
     * Deliberately plain text rather than MiniMessage: a dialog text input holds characters, so a
     * template with tags would put the tags themselves in front of the officer, and whatever they
     * left in there would then be stored as the sentencing reason.
     *
     * @return the pre-filled reason, empty when none is configured
     */
    public @NotNull String getAutoReason() {
        if (autoReason == null || autoReason.isBlank()) {
            return "";
        }

        String resolved = autoReason;
        for (Map.Entry<String, String> placeholder : placeholders.entrySet()) {
            resolved = resolved.replace(placeholder.getKey(), placeholder.getValue());
        }

        // Cut to the box: %wanted_reasons% grows with the record, and an over-long initial value
        // is refused by Paper, taking the whole dialog down with it.
        int maxLength = getJailingReasonInputMaxLength();

        return resolved.length() <= maxLength ? resolved : resolved.substring(0, maxLength);
    }

    /**
     * Minutes of sentence suggested per wanted level, floored at zero so a negative config cannot
     * propose a sentence that runs backwards.
     */
    public int getMinutesPerWantedPoint() {
        return Math.max(0, minutesPerWantedPoint);
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getSendToJailButton() {
        return MiniMessageUtil.parseOrPlain(sendToJailButtonMiniMessage, placeholders);
    }

    public int getSendToJailButtonWidth() {
        return sendToJailButtonWidth;
    }

    public @NotNull Component getCancelButton() {
        return MiniMessageUtil.parseOrPlain(cancelButtonMiniMessage, placeholders);
    }

    public int getCancelButtonWidth() {
        return cancelButtonWidth;
    }

    public @NotNull Component getInfoText() {
        return MiniMessageUtil.parseOrPlain(infoTextMiniMessage, placeholders);
    }

    /**
     * The line that stands in for the jail time fields when the target is a fugitive: what they go
     * back to serving, worked out by the plugin.
     *
     * @param sentence placeholders {@code %owed%}, {@code %at_large%} and {@code %total%}, formatted
     * @return the line, or null when the template is blank
     */
    public @Nullable Component getFugitiveReturn(@NotNull Map<String, String> sentence) {
        if (fugitiveReturnMiniMessage == null || fugitiveReturnMiniMessage.isBlank()) {
            return null;
        }
        Map<String, String> all = new HashMap<>(placeholders);
        all.putAll(sentence);
        return MiniMessageUtil.parseOrPlain(fugitiveReturnMiniMessage, all);
    }

    public int getInfoTextWidth() {
        return infoTextWidth;
    }

    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getSendToJailButtonMiniMessage() { return sendToJailButtonMiniMessage; }
    public @NotNull String getCancelButtonMiniMessage() { return cancelButtonMiniMessage; }
    public @NotNull String getInfoTextMiniMessage() { return infoTextMiniMessage; }

    public int getJailingReasonInputWidth() {
        return jailingReasonInputWidth;
    }

    public @NotNull Component getJailingReasonInputLabelMiniMessage() {
        return MiniMessageUtil.parseOrPlain(jailingReasonInputLabelMiniMessage, placeholders);
    }

    /** Never zero: Paper refuses to build an input whose starting value is longer than its maximum. */
    public @Positive int getJailingReasonInputMaxLength() {
        return jailingReasonInputMaxLength > 0 ? jailingReasonInputMaxLength : DEFAULT_REASON_MAX_LENGTH;
    }

    public @Positive int getJailingReasonInputMaxLines(){
        return jailingReasonInputMaxLines;
    }

    public @Positive int getJailingReasonMaxHeight(){
        return jailingReasonInputMaxHeight;
    }

    public @NotNull Component getTimeAmountInputLabel() {
        return MiniMessageUtil.parseOrPlain(timeAmountInputLabelMiniMessage, placeholders);
    }

    public int getTimeAmountInputWidth() {
        return timeAmountInputWidth;
    }

    public @Positive int getTimeAmountInputMaxLength() {
        return timeAmountInputMaxLength;
    }

    /**
     * The top of the jail time slider, never below the minimum of 1. A missing key loads as 0, so
     * the default lives here rather than in the file: an absent setting must still produce a
     * usable slider.
     */
    public int getTimeAmountMax() {
        return timeAmountMax > MINIMUM_TIME_AMOUNT ? timeAmountMax : DEFAULT_TIME_AMOUNT_MAX;
    }

    public @NotNull Component getTimeUnitInputLabel() {
        return MiniMessageUtil.parseOrPlain(timeUnitInputLabelMiniMessage, placeholders);
    }

    public int getTimeUnitInputWidth() {
        return timeUnitInputWidth;
    }

    public @NotNull Component getTimeUnitSecondsLabel() {
        return MiniMessageUtil.parseOrPlain(timeUnitSecondsLabelMiniMessage, placeholders);
    }

    public @NotNull Component getTimeUnitMinutesLabel() {
        return MiniMessageUtil.parseOrPlain(timeUnitMinutesLabelMiniMessage, placeholders);
    }

    public @NotNull Component getTimeUnitHoursLabel() {
        return MiniMessageUtil.parseOrPlain(timeUnitHoursLabelMiniMessage, placeholders);
    }

    public @NotNull Component getTimeUnitDaysLabel() {
        return MiniMessageUtil.parseOrPlain(timeUnitDaysLabelMiniMessage, placeholders);
    }
}
