package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the wanted-entry creation dialog opened by {@code /wanted create <player>}.
 * <p>
 * Screen-wide placeholders: {@code %player_name%} (who the entry is for) and
 * {@code %officer_name%} (who is filing it).
 * <p>
 * The chat replies also resolve {@code %victim_name%}, {@code %amount%}, {@code %sentence%},
 * {@code %fine%} and {@code %wanted_level%} where they make sense. A blank chat template falls back to plain text at the
 * call site, so an unfilled file never answers with silence.
 */
public class WantedCreateMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;
    private static final int DEFAULT_MAX_LENGTH = 128;

    /** The top of the jail time slider when {@code sentence-amount-max} is zero or less, as the jail dialog's is. */
    private static final int DEFAULT_SENTENCE_AMOUNT_MAX = 200;

    /** The top of the fine slider when {@code fine-amount-max} is zero or less. */
    private static final int DEFAULT_FINE_AMOUNT_MAX = 10_000;

    /** What the client allows a multi-line text box: at most this many lines, at most this tall. */
    private static final int MOST_REASON_LINES = 100;
    private static final int TALLEST_REASON_HEIGHT = 512;

    private final String menuTitleMiniMessage;

    private final String infoTextMiniMessage;

    private final int infoTextWidth;

    private final int inputWidth;

    private final String reasonLabelMiniMessage;

    private final int reasonInputMaxLength;

    private final int reasonInputLines;

    private final int reasonInputHeight;

    private final String victimLabelMiniMessage;

    private final int victimInputMaxLength;

    private final String sentenceAmountInputLabelMiniMessage;

    private final int sentenceAmountInitial;

    private final int sentenceAmountMax;

    private final String sentenceUnitInputLabelMiniMessage;

    private final String sentenceUnitMinutesLabelMiniMessage;

    private final String sentenceUnitHoursLabelMiniMessage;

    private final String sentenceUnitDaysLabelMiniMessage;

    private final String fineAmountInputLabelMiniMessage;

    private final int fineAmountInitial;

    private final int fineAmountMax;

    private final int fineAmountStep;

    private final String confirmButtonMiniMessage;

    private final int confirmButtonWidth;

    private final String cancelButtonMiniMessage;

    private final int cancelButtonWidth;

    private final String createdMiniMessage;

    private final String unknownVictimMiniMessage;

    private final String missingReasonMiniMessage;

    private final @NotNull Map<String, String> placeholders;

    public WantedCreateMenuConfig(@NotNull WantedCreateMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = settings.menuTitleMiniMessage();
        this.infoTextMiniMessage = settings.infoTextMiniMessage();
        this.infoTextWidth = settings.infoTextWidth();
        this.inputWidth = settings.inputWidth();
        this.reasonLabelMiniMessage = settings.reasonLabelMiniMessage();
        this.reasonInputMaxLength = settings.reasonInputMaxLength();
        this.reasonInputLines = settings.reasonInputLines();
        this.reasonInputHeight = settings.reasonInputHeight();
        this.victimLabelMiniMessage = settings.victimLabelMiniMessage();
        this.victimInputMaxLength = settings.victimInputMaxLength();
        this.sentenceAmountInputLabelMiniMessage = settings.sentenceAmountInputLabelMiniMessage();
        this.sentenceAmountInitial = settings.sentenceAmountInitial();
        this.sentenceAmountMax = settings.sentenceAmountMax();
        this.sentenceUnitInputLabelMiniMessage = settings.sentenceUnitInputLabelMiniMessage();
        this.sentenceUnitMinutesLabelMiniMessage = settings.sentenceUnitMinutesLabelMiniMessage();
        this.sentenceUnitHoursLabelMiniMessage = settings.sentenceUnitHoursLabelMiniMessage();
        this.sentenceUnitDaysLabelMiniMessage = settings.sentenceUnitDaysLabelMiniMessage();
        this.fineAmountInputLabelMiniMessage = settings.fineAmountInputLabelMiniMessage();
        this.fineAmountInitial = settings.fineAmountInitial();
        this.fineAmountMax = settings.fineAmountMax();
        this.fineAmountStep = settings.fineAmountStep();
        this.confirmButtonMiniMessage = settings.confirmButtonMiniMessage();
        this.confirmButtonWidth = settings.confirmButtonWidth();
        this.cancelButtonMiniMessage = settings.cancelButtonMiniMessage();
        this.cancelButtonWidth = settings.cancelButtonWidth();
        this.createdMiniMessage = settings.createdMiniMessage();
        this.unknownVictimMiniMessage = settings.unknownVictimMiniMessage();
        this.missingReasonMiniMessage = settings.missingReasonMiniMessage();
        this.placeholders = Map.copyOf(placeholders);
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getInfoText() {
        return MiniMessageUtil.parseOrPlain(infoTextMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInfoTextWidth() {
        return clampWidth(infoTextWidth);
    }

    /**
     * The width of every input on the screen - reason, victim, jail time and unit - so the form
     * lines up as one column.
     */
    public @Range(from = 1, to = 1024) int getInputWidth() {
        return clampWidth(inputWidth);
    }

    public @NotNull Component getReasonLabel() {
        return MiniMessageUtil.parseOrPlain(reasonLabelMiniMessage, placeholders);
    }

    public int getReasonInputMaxLength() {
        return reasonInputMaxLength > 0 ? reasonInputMaxLength : DEFAULT_MAX_LENGTH;
    }

    /** Lines the reason box holds, at least one: a box of no lines is not a box. */
    public int getReasonInputLines() {
        return Math.clamp(reasonInputLines, 1, MOST_REASON_LINES);
    }

    /** Height of the reason box in pixels, inside what the client will draw. */
    public int getReasonInputHeight() {
        return Math.clamp(reasonInputHeight, 1, TALLEST_REASON_HEIGHT);
    }

    public @NotNull Component getVictimLabel() {
        return MiniMessageUtil.parseOrPlain(victimLabelMiniMessage, placeholders);
    }

    /**
     * Never shorter than a UUID: the box accepts one, and a box that cannot hold what it accepts
     * silently truncates the identifier into something that resolves to nobody.
     */
    public int getVictimInputMaxLength() {
        return Math.max(36, victimInputMaxLength);
    }

    public @NotNull Component getSentenceAmountInputLabel() {
        return MiniMessageUtil.parseOrPlain(sentenceAmountInputLabelMiniMessage, placeholders);
    }

    /** The top of the jail time slider, in whichever unit is picked. Zero or less reads as 200. */
    public int getSentenceAmountMax() {
        return sentenceAmountMax > 0 ? sentenceAmountMax : DEFAULT_SENTENCE_AMOUNT_MAX;
    }

    /** Where the jail time slider starts, inside its range: a start outside it will not render. */
    public int getSentenceAmountInitial() {
        return Math.clamp(sentenceAmountInitial, 0, getSentenceAmountMax());
    }

    public @NotNull Component getSentenceUnitInputLabel() {
        return MiniMessageUtil.parseOrPlain(sentenceUnitInputLabelMiniMessage, placeholders);
    }

    public @NotNull Component getSentenceUnitMinutesLabel() {
        return MiniMessageUtil.parseOrPlain(sentenceUnitMinutesLabelMiniMessage, placeholders);
    }

    public @NotNull Component getSentenceUnitHoursLabel() {
        return MiniMessageUtil.parseOrPlain(sentenceUnitHoursLabelMiniMessage, placeholders);
    }

    public @NotNull Component getSentenceUnitDaysLabel() {
        return MiniMessageUtil.parseOrPlain(sentenceUnitDaysLabelMiniMessage, placeholders);
    }

    public @NotNull Component getFineAmountInputLabel() {
        return MiniMessageUtil.parseOrPlain(fineAmountInputLabelMiniMessage, placeholders);
    }

    /** The top of the fine slider, in whole units of money. Zero or less reads as 10,000. */
    public int getFineAmountMax() {
        return fineAmountMax > 0 ? fineAmountMax : DEFAULT_FINE_AMOUNT_MAX;
    }

    /** Where the fine slider starts, inside its range: a start outside it will not render. */
    public int getFineAmountInitial() {
        return Math.clamp(fineAmountInitial, 0, getFineAmountMax());
    }

    /** How far one notch of the fine slider moves it. Zero or less reads as 1. */
    public int getFineAmountStep() {
        return Math.clamp(fineAmountStep, 1, getFineAmountMax());
    }

    public @NotNull Component getConfirmButton() {
        return MiniMessageUtil.parseOrPlain(confirmButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getConfirmButtonWidth() {
        return clampWidth(confirmButtonWidth);
    }

    public @NotNull Component getCancelButton() {
        return MiniMessageUtil.parseOrPlain(cancelButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCancelButtonWidth() {
        return clampWidth(cancelButtonWidth);
    }

    public @Nullable Component getCreatedMessage(@NotNull Map<String, String> extraPlaceholders) {
        return parseOrNull(createdMiniMessage, extraPlaceholders);
    }

    public @Nullable Component getUnknownVictimMessage(@NotNull Map<String, String> extraPlaceholders) {
        return parseOrNull(unknownVictimMiniMessage, extraPlaceholders);
    }

    public @Nullable Component getMissingReasonMessage() {
        return parseOrNull(missingReasonMiniMessage, Map.of());
    }

    /**
     * Parses a chat template, treating a blank one as disabled so the call site can fall back to
     * plain text instead of answering with an empty line.
     */
    private @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> extraPlaceholders) {
        if (template == null || template.isBlank()) {
            return null;
        }

        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(extraPlaceholders);
        return MiniMessageUtil.parseOrPlain(template, merged);
    }

    private static @Range(from = 1, to = 1024) int clampWidth(int width) {
        return width >= 1 && width <= 1024 ? width : DEFAULT_WIDTH;
    }
}
