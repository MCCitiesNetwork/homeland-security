package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.List;
import java.util.Map;

@Configurable(name = "GeneratedJailConfirmMenuConfig")
public class JailConfirmMenuConfig implements DialogConfig {

    /** The lowest the jail time slider goes; a zero-length sentence would read as a pardon. */
    public static final int MINIMUM_TIME_AMOUNT = 1;

    /** Used when {@code time-amount-max} is absent or nonsense. */
    private static final int DEFAULT_TIME_AMOUNT_MAX = 200;

    /** Used when the configured reason length is missing or not positive. */
    private static final int DEFAULT_REASON_MAX_LENGTH = 1200;

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "MiniMessage for the menu title")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "send-to-jail-button-minimessage", comment = "MiniMessage for the send to jail button")
    private final String sendToJailButtonMiniMessage;

    @ConfigValue(fieldName = "send-to-jail-button-width", comment = "width of the send to jail button in pixels")
    private final int sendToJailButtonWidth;

    @ConfigValue(fieldName = "cancel-button-minimessage", comment = "MiniMessage for the cancel button. Placeholders: %player_name%, %jail_name%")
    private final String cancelButtonMiniMessage;

    @ConfigValue(fieldName = "cancel-button-width")
    private final int cancelButtonWidth;

    @ConfigValue(fieldName = "info-text-minimessage")
    private final String infoTextMiniMessage;

    @ConfigValue(fieldName = "info-text-width")
    private final int infoTextWidth;

    @ConfigValue(fieldName = "jailing-reason-input-max-length")
    private final int jailingReasonInputMaxLength;

    @ConfigValue(fieldName = "jailing-reason-input-max-lines")
    private final int jailingReasonInputMaxLines;

    @ConfigValue(fieldName = "jailing-reason-input-max-height")
    private final int jailingReasonInputMaxHeight;

    @ConfigValue(fieldName = "jailing-reason-input-width")
    private final int jailingReasonInputWidth;

    @ConfigValue(fieldName = "jailing-reason-input-label-minimessage")
    private final String jailingReasonInputLabelMiniMessage;

    @ConfigValue(fieldName = "time-amount-input-label-minimessage", comment = "MiniMessage for the time amount input label")
    private final String timeAmountInputLabelMiniMessage;

    @ConfigValue(fieldName = "time-amount-input-width", comment = "Width of the time amount input in pixels")
    private final int timeAmountInputWidth;

    @ConfigValue(fieldName = "time-amount-input-max-length", comment = "Maximum length for the time amount input")
    private final int timeAmountInputMaxLength;

    @ConfigValue(fieldName = "time-amount-max", comment = "Highest number the jail time slider goes up to, in whichever unit is selected. 0 or missing uses 200. The floor is always 1: a zero-length sentence would expire on the next tick and read as a pardon.")
    private final int timeAmountMax;

    @ConfigValue(fieldName = "time-unit-input-label-minimessage", comment = "MiniMessage for the time unit input label")
    private final String timeUnitInputLabelMiniMessage;

    @ConfigValue(fieldName = "time-unit-input-width", comment = "Width of the time unit input in pixels")
    private final int timeUnitInputWidth;

    @ConfigValue(fieldName = "time-unit-seconds-label-minimessage", comment = "MiniMessage for the 'seconds' option label")
    private final String timeUnitSecondsLabelMiniMessage;

    @ConfigValue(fieldName = "time-unit-minutes-label-minimessage", comment = "MiniMessage for the 'minutes' option label")
    private final String timeUnitMinutesLabelMiniMessage;

    @ConfigValue(fieldName = "time-unit-hours-label-minimessage", comment = "MiniMessage for the 'hours' option label")
    private final String timeUnitHoursLabelMiniMessage;

    @ConfigValue(fieldName = "time-unit-days-label-minimessage", comment = "MiniMessage for the 'days' option label")
    private final String timeUnitDaysLabelMiniMessage;

    @ConfigValue(fieldName = "auto-reason", comment = "Reason the box starts filled with, which the officer may overwrite. Plain text, NOT MiniMessage: it goes into a text box, not a chat line. Placeholders: %player_name%, %jail_name%, %wanted_level%, %wanted_reasons% (every reason filed since their last jailing; earlier ones were already served for). Leave empty to start with an empty box.")
    private final String autoReason;

    @ConfigValue(fieldName = "wanted-reasons-separator", comment = "What goes between the reasons in %wanted_reasons%. Blank uses a comma and a space.")
    private final String wantedReasonsSeparator;

    @ConfigValue(fieldName = "wanted-reasons-empty", comment = "What %wanted_reasons% reads as when nothing is outstanding. Blank uses 'no outstanding reports'.")
    private final String wantedReasonsEmpty;

    @ConfigValue(fieldName = "minutes-per-wanted-point", comment = "Minutes of sentence the slider starts at, per wanted level the target has. The officer may change it. Zero or missing starts the slider at its minimum.")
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
            int minutesPerWantedPoint,
            @NotNull String wantedReasonsSeparator,
            @NotNull String wantedReasonsEmpty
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
        this.wantedReasonsSeparator = wantedReasonsSeparator;
        this.wantedReasonsEmpty = wantedReasonsEmpty;
        this.placeholders = Map.of();
        this.jailingReasonInputLabelMiniMessage = jailingReasonInputLabelMiniMessage;
        this.jailingReasonInputWidth = jailingReasonInputWidth;
        this.jailingReasonInputMaxLength = jailingReasonInputMaxLength;
        this.jailingReasonInputMaxHeight = jailingReasonInputMaxHeight;
        this.jailingReasonInputMaxLines = jailingReasonInputMaxLines;
    }

    public JailConfirmMenuConfig(
            @NotNull GeneratedJailConfirmMenuConfig config,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = config.getMenuTitleMiniMessage();
        this.sendToJailButtonMiniMessage = config.getSendToJailButtonMiniMessage();
        this.sendToJailButtonWidth = config.getSendToJailButtonWidth();
        this.cancelButtonMiniMessage = config.getCancelButtonMiniMessage();
        this.cancelButtonWidth = config.getCancelButtonWidth();
        this.infoTextMiniMessage = config.getInfoTextMiniMessage();
        this.infoTextWidth = config.getInfoTextWidth();
        this.placeholders = placeholders;

        // Jailing reason input
        this.jailingReasonInputLabelMiniMessage = config.getJailingReasonInputLabelMiniMessage();
        this.jailingReasonInputWidth = config.getJailingReasonInputWidth();
        this.jailingReasonInputMaxLength = config.getJailingReasonInputMaxLength();
        this.jailingReasonInputMaxLines = config.getJailingReasonInputMaxLines();
        this.jailingReasonInputMaxHeight = config.getJailingReasonInputMaxHeight();

        // Time amount input
        this.timeAmountInputLabelMiniMessage = config.getTimeAmountInputLabelMiniMessage();
        this.timeAmountInputWidth = config.getTimeAmountInputWidth();
        this.timeAmountInputMaxLength = config.getTimeAmountInputMaxLength();
        this.timeAmountMax = config.getTimeAmountMax();

        // Time unit input
        this.timeUnitInputLabelMiniMessage = config.getTimeUnitInputLabelMiniMessage();
        this.timeUnitInputWidth = config.getTimeUnitInputWidth();
        this.timeUnitSecondsLabelMiniMessage = config.getTimeUnitSecondsLabelMiniMessage();
        this.timeUnitMinutesLabelMiniMessage = config.getTimeUnitMinutesLabelMiniMessage();
        this.timeUnitHoursLabelMiniMessage = config.getTimeUnitHoursLabelMiniMessage();
        this.timeUnitDaysLabelMiniMessage = config.getTimeUnitDaysLabelMiniMessage();

        // Auto-filled starting values
        this.autoReason = config.getAutoReason();
        this.minutesPerWantedPoint = config.getMinutesPerWantedPoint();
        this.wantedReasonsSeparator = config.getWantedReasonsSeparator();
        this.wantedReasonsEmpty = config.getWantedReasonsEmpty();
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
            @NotNull GeneratedJailConfirmMenuConfig generated,
            @NotNull List<String> reasons
    ) {
        if (reasons.isEmpty()) {
            String empty = generated.getWantedReasonsEmpty();
            return empty == null || empty.isBlank() ? "no outstanding reports" : empty;
        }

        String separator = generated.getWantedReasonsSeparator();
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
