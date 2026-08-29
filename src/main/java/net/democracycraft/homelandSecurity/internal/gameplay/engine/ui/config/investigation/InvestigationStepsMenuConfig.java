package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedInvestigationStepsMenuConfig")
public class InvestigationStepsMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 250;

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the steps menu (MiniMessage). Placeholders: %investigation_title%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "step-entry-minimessage", comment = "One row per step (MiniMessage). Placeholders: %step_number%, %total_steps%, %step_name%, %step_status%")
    private final String stepEntryMiniMessage;

    @ConfigValue(fieldName = "step-entry-width", comment = "Width of each step row (1-1024)")
    private final int stepEntryWidth;

    @ConfigValue(fieldName = "status-completed-minimessage", comment = "What %step_status% reads as for a finished step (MiniMessage).")
    private final String statusCompletedMiniMessage;

    @ConfigValue(fieldName = "status-current-minimessage", comment = "What %step_status% reads as for the step the detective is on (MiniMessage).")
    private final String statusCurrentMiniMessage;

    @ConfigValue(fieldName = "status-pending-minimessage", comment = "What %step_status% reads as for a step not reached yet (MiniMessage).")
    private final String statusPendingMiniMessage;

    @ConfigValue(fieldName = "track-button-minimessage", comment = "Button pinning this investigation to the action bar (MiniMessage). Placeholders: %investigation_title%")
    private final String trackButtonMiniMessage;

    @ConfigValue(fieldName = "track-button-width", comment = "Width of the track button (1-1024)")
    private final int trackButtonWidth;

    @ConfigValue(fieldName = "track-confirmed-minimessage", comment = "Chat reply once the action bar is pinned to this investigation (MiniMessage). Placeholders: %investigation_title%. Leave empty for no reply.")
    private final String trackConfirmedMiniMessage;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Back button, returns to the investigation menu (MiniMessage).")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button (1-1024)")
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

    public InvestigationStepsMenuConfig(@NotNull GeneratedInvestigationStepsMenuConfig generated, @NotNull Map<String, String> placeholders) {
        this(
                generated.getMenuTitleMiniMessage(),
                generated.getStepEntryMiniMessage(),
                generated.getStepEntryWidth(),
                generated.getStatusCompletedMiniMessage(),
                generated.getStatusCurrentMiniMessage(),
                generated.getStatusPendingMiniMessage(),
                generated.getTrackButtonMiniMessage(),
                generated.getTrackButtonWidth(),
                generated.getTrackConfirmedMiniMessage(),
                generated.getBackButtonMiniMessage(),
                generated.getBackButtonWidth(),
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
