package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
 * The chat replies also resolve {@code %victim_name%}, {@code %amount%} and {@code %wanted_level%}
 * where they make sense. A blank chat template falls back to plain text at the call site, so an
 * unfilled file never answers with silence.
 */
@Configurable(name = "GeneratedWantedCreateMenuConfig")
public class WantedCreateMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;
    private static final int DEFAULT_MAX_LENGTH = 128;

    /** Bounds the slider is clamped into, so a bad config cannot produce an unusable dialog. */
    private static final int LOWEST_POINTS = 1;
    private static final int HIGHEST_POINTS = 100;

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the create-wanted dialog (MiniMessage). Placeholders: %player_name%, %officer_name%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "info-text-minimessage", comment = "Line above the inputs (MiniMessage). Same placeholders as the title.")
    private final String infoTextMiniMessage;

    @ConfigValue(fieldName = "info-text-width", comment = "Width of the info line (1-1024)")
    private final int infoTextWidth;

    @ConfigValue(fieldName = "reason-input-label-minimessage", comment = "Label of the reason box (MiniMessage). Same placeholders as the title.")
    private final String reasonInputLabelMiniMessage;

    @ConfigValue(fieldName = "reason-input-width", comment = "Width of the reason box (1-1024)")
    private final int reasonInputWidth;

    @ConfigValue(fieldName = "reason-input-max-length", comment = "Longest reason that can be typed.")
    private final int reasonInputMaxLength;

    @ConfigValue(fieldName = "victim-input-label-minimessage", comment = "Label of the victim box (MiniMessage). The name typed there has to belong to a real account; it is stored as that account's UUID.")
    private final String victimInputLabelMiniMessage;

    @ConfigValue(fieldName = "victim-input-width", comment = "Width of the victim box (1-1024)")
    private final int victimInputWidth;

    @ConfigValue(fieldName = "victim-input-max-length", comment = "Longest victim name that can be typed. A UUID needs 36.")
    private final int victimInputMaxLength;

    @ConfigValue(fieldName = "points-input-label-minimessage", comment = "Label of the wanted points slider (MiniMessage). Same placeholders as the title.")
    private final String pointsInputLabelMiniMessage;

    @ConfigValue(fieldName = "points-input-width", comment = "Width of the points slider (1-1024)")
    private final int pointsInputWidth;

    @ConfigValue(fieldName = "points-minimum", comment = "Fewest wanted points an entry may add. Clamped to 1: an entry that adds nothing would be filed and change nothing.")
    private final int pointsMinimum;

    @ConfigValue(fieldName = "points-maximum", comment = "Most wanted points an entry may add, clamped to 100.")
    private final int pointsMaximum;

    @ConfigValue(fieldName = "confirm-button-minimessage", comment = "Text of the button that files the entry (MiniMessage).")
    private final String confirmButtonMiniMessage;

    @ConfigValue(fieldName = "confirm-button-width", comment = "Width of the confirm button (1-1024)")
    private final int confirmButtonWidth;

    @ConfigValue(fieldName = "cancel-button-minimessage", comment = "Text of the cancel button (MiniMessage).")
    private final String cancelButtonMiniMessage;

    @ConfigValue(fieldName = "cancel-button-width", comment = "Width of the cancel button (1-1024)")
    private final int cancelButtonWidth;

    @ConfigValue(fieldName = "created-minimessage", comment = "Chat reply once the entry is filed (MiniMessage). Placeholders: %player_name%, %officer_name%, %victim_name%, %amount%, %wanted_level%")
    private final String createdMiniMessage;

    @ConfigValue(fieldName = "unknown-victim-minimessage", comment = "Chat reply when the typed victim does not belong to any account (MiniMessage). Placeholders: %player_name%, %officer_name%, %victim_name%")
    private final String unknownVictimMiniMessage;

    @ConfigValue(fieldName = "missing-reason-minimessage", comment = "Chat reply when the reason was left empty (MiniMessage). Same placeholders as the title.")
    private final String missingReasonMiniMessage;

    private final @NotNull Map<String, String> placeholders;

    public WantedCreateMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String infoTextMiniMessage,
            int infoTextWidth,
            @NotNull String reasonInputLabelMiniMessage,
            int reasonInputWidth,
            int reasonInputMaxLength,
            @NotNull String victimInputLabelMiniMessage,
            int victimInputWidth,
            int victimInputMaxLength,
            @NotNull String pointsInputLabelMiniMessage,
            int pointsInputWidth,
            int pointsMinimum,
            int pointsMaximum,
            @NotNull String confirmButtonMiniMessage,
            int confirmButtonWidth,
            @NotNull String cancelButtonMiniMessage,
            int cancelButtonWidth,
            @NotNull String createdMiniMessage,
            @NotNull String unknownVictimMiniMessage,
            @NotNull String missingReasonMiniMessage,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.infoTextMiniMessage = infoTextMiniMessage;
        this.infoTextWidth = infoTextWidth;
        this.reasonInputLabelMiniMessage = reasonInputLabelMiniMessage;
        this.reasonInputWidth = reasonInputWidth;
        this.reasonInputMaxLength = reasonInputMaxLength;
        this.victimInputLabelMiniMessage = victimInputLabelMiniMessage;
        this.victimInputWidth = victimInputWidth;
        this.victimInputMaxLength = victimInputMaxLength;
        this.pointsInputLabelMiniMessage = pointsInputLabelMiniMessage;
        this.pointsInputWidth = pointsInputWidth;
        this.pointsMinimum = pointsMinimum;
        this.pointsMaximum = pointsMaximum;
        this.confirmButtonMiniMessage = confirmButtonMiniMessage;
        this.confirmButtonWidth = confirmButtonWidth;
        this.cancelButtonMiniMessage = cancelButtonMiniMessage;
        this.cancelButtonWidth = cancelButtonWidth;
        this.createdMiniMessage = createdMiniMessage;
        this.unknownVictimMiniMessage = unknownVictimMiniMessage;
        this.missingReasonMiniMessage = missingReasonMiniMessage;
        this.placeholders = Map.copyOf(placeholders);
    }

    public WantedCreateMenuConfig(@NotNull GeneratedWantedCreateMenuConfig generated, @NotNull Map<String, String> placeholders) {
        this(
                generated.getMenuTitleMiniMessage(),
                generated.getInfoTextMiniMessage(),
                generated.getInfoTextWidth(),
                generated.getReasonInputLabelMiniMessage(),
                generated.getReasonInputWidth(),
                generated.getReasonInputMaxLength(),
                generated.getVictimInputLabelMiniMessage(),
                generated.getVictimInputWidth(),
                generated.getVictimInputMaxLength(),
                generated.getPointsInputLabelMiniMessage(),
                generated.getPointsInputWidth(),
                generated.getPointsMinimum(),
                generated.getPointsMaximum(),
                generated.getConfirmButtonMiniMessage(),
                generated.getConfirmButtonWidth(),
                generated.getCancelButtonMiniMessage(),
                generated.getCancelButtonWidth(),
                generated.getCreatedMiniMessage(),
                generated.getUnknownVictimMiniMessage(),
                generated.getMissingReasonMiniMessage(),
                placeholders
        );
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

    public @NotNull Component getReasonInputLabel() {
        return MiniMessageUtil.parseOrPlain(reasonInputLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getReasonInputWidth() {
        return clampWidth(reasonInputWidth);
    }

    public int getReasonInputMaxLength() {
        return reasonInputMaxLength > 0 ? reasonInputMaxLength : DEFAULT_MAX_LENGTH;
    }

    public @NotNull Component getVictimInputLabel() {
        return MiniMessageUtil.parseOrPlain(victimInputLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getVictimInputWidth() {
        return clampWidth(victimInputWidth);
    }

    /**
     * Never shorter than a UUID: the box accepts one, and a box that cannot hold what it accepts
     * silently truncates the identifier into something that resolves to nobody.
     */
    public int getVictimInputMaxLength() {
        return Math.max(36, victimInputMaxLength);
    }

    public @NotNull Component getPointsInputLabel() {
        return MiniMessageUtil.parseOrPlain(pointsInputLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPointsInputWidth() {
        return clampWidth(pointsInputWidth);
    }

    /**
     * Fewest points an entry may add, never below one: filing an entry that changes nothing writes
     * no history row at all, so the officer would get no feedback and no record.
     */
    public int getPointsMinimum() {
        return Math.clamp(pointsMinimum, LOWEST_POINTS, HIGHEST_POINTS);
    }

    /**
     * Most points an entry may add, never below the minimum - an inverted range would make the
     * slider refuse to render.
     */
    public int getPointsMaximum() {
        return Math.clamp(Math.max(pointsMaximum, getPointsMinimum()), LOWEST_POINTS, HIGHEST_POINTS);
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
