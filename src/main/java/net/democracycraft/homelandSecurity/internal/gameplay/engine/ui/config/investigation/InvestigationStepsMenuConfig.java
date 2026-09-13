package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the steps menu: a detective's path through one investigation, one row per step.
 * <p>
 * Screen-wide placeholders come from the investigation ({@code %investigation_title%} and the
 * rest of its own placeholder map). Each row additionally resolves {@code %step_number%},
 * {@code %total_steps%}, {@code %step_name%} and {@code %step_status%} - the status text being one
 * of the three configurable labels below.
 */
public class InvestigationStepsMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 250;

    private final String menuTitleMiniMessage;

    private final String stepEntryMiniMessage;

    private final int stepEntryWidth;

    private final String statusCompletedMiniMessage;

    private final String statusCurrentMiniMessage;

    private final String statusPendingMiniMessage;

    private final String trackButtonMiniMessage;

    private final int trackButtonWidth;

    private final String trackConfirmedMiniMessage;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    private final @NotNull Map<String, String> placeholders;

    public InvestigationStepsMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String stepEntryMiniMessage,
            int stepEntryWidth,
            @NotNull String statusCompletedMiniMessage,
            @NotNull String statusCurrentMiniMessage,
            @NotNull String statusPendingMiniMessage,
            @NotNull String trackButtonMiniMessage,
            int trackButtonWidth,
            @NotNull String trackConfirmedMiniMessage,
            @NotNull String backButtonMiniMessage,
            int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.stepEntryMiniMessage = stepEntryMiniMessage;
        this.stepEntryWidth = stepEntryWidth;
        this.statusCompletedMiniMessage = statusCompletedMiniMessage;
        this.statusCurrentMiniMessage = statusCurrentMiniMessage;
        this.statusPendingMiniMessage = statusPendingMiniMessage;
        this.trackButtonMiniMessage = trackButtonMiniMessage;
        this.trackButtonWidth = trackButtonWidth;
        this.trackConfirmedMiniMessage = trackConfirmedMiniMessage;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = Map.copyOf(placeholders);
    }

    public InvestigationStepsMenuConfig(@NotNull InvestigationStepsMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.stepEntryMiniMessage(),
                settings.stepEntryWidth(),
                settings.statusCompletedMiniMessage(),
                settings.statusCurrentMiniMessage(),
                settings.statusPendingMiniMessage(),
                settings.trackButtonMiniMessage(),
                settings.trackButtonWidth(),
                settings.trackConfirmedMiniMessage(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    /**
     * Renders one step row, merging the row's placeholders over the screen's.
     */
    public @NotNull Component getStepEntry(@NotNull Map<String, String> rowPlaceholders) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(rowPlaceholders);
        return MiniMessageUtil.parseOrPlain(stepEntryMiniMessage, merged);
    }

    public @Range(from = 1, to = 1024) int getStepEntryWidth() {
        return clampWidth(stepEntryWidth);
    }

    /**
     * The status label of a row, already rendered to plain text so it can ride in
     * {@code %step_status%} inside the row template.
     */
    public @NotNull String getStatusLabel(@NotNull StepRowStatus status) {
        String template = switch (status) {
            case COMPLETED -> statusCompletedMiniMessage;
            case CURRENT -> statusCurrentMiniMessage;
            case PENDING -> statusPendingMiniMessage;
        };
        return template == null ? status.name().toLowerCase() : template;
    }

    /**
     * The three states a row can be in.
     */
    public enum StepRowStatus {
        COMPLETED,
        CURRENT,
        PENDING
    }

    public @NotNull Component getTrackButton() {
        return MiniMessageUtil.parseOrPlain(trackButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getTrackButtonWidth() {
        return clampWidth(trackButtonWidth);
    }

    /**
     * The chat reply confirming the pin, or null when the template is blank (disabled).
     */
    public @NotNull Component getTrackConfirmed() {
        return MiniMessageUtil.parseOrPlain(trackConfirmedMiniMessage, placeholders);
    }

    public boolean hasTrackConfirmed() {
        return trackConfirmedMiniMessage != null && !trackConfirmedMiniMessage.isBlank();
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return clampWidth(backButtonWidth);
    }

    /**
     * Serializes a status label with placeholders applied, for embedding into the row template.
     */
    public @NotNull String renderStatusLabel(@NotNull StepRowStatus status) {
        return PlainTextComponentSerializer.plainText()
                .serialize(MiniMessageUtil.parseOrPlain(getStatusLabel(status), placeholders));
    }

    private static @Range(from = 1, to = 1024) int clampWidth(int width) {
        return width >= 1 && width <= 1024 ? width : DEFAULT_WIDTH;
    }
}
