package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the investigation detail menu.
 * Shows detailed information about a single investigation with navigation to sub-sections.
 * <p>
 * Available placeholders (inherited from InvestigationMenuConfig):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %investigation_status%} - The current status of the investigation</li>
 * </ul>
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %victim_name%} - The name of the victim</li>
 *   <li>{@code %clue_count%} - Number of clues in the investigation</li>
 *   <li>{@code %suspect_count%} - Number of suspects in the investigation</li>
 * </ul>
 */
@Configurable(name = "GeneratedInvestigationDetailMenuConfig")
public class InvestigationDetailMenuConfig extends InvestigationMenuConfig {

    @ConfigValue(fieldName = "view-clues-button-minimessage", comment = "Text for the view clues button. Placeholders: %clue_count%")
    private final String viewCluesButtonMiniMessage;

    @ConfigValue(fieldName = "view-clues-button-width", comment = "Width of view clues button in pixels")
    private final int viewCluesButtonWidth;

    @ConfigValue(fieldName = "view-suspects-button-minimessage", comment = "Text for the view suspects button. Placeholders: %suspect_count%")
    private final String viewSuspectsButtonMiniMessage;

    @ConfigValue(fieldName = "view-suspects-button-width", comment = "Width of view suspects button in pixels")
    private final int viewSuspectsButtonWidth;

    @ConfigValue(fieldName = "view-crime-scene-button-minimessage", comment = "Text for the view crime scene button")
    private final String viewCrimeSceneButtonMiniMessage;

    @ConfigValue(fieldName = "view-crime-scene-button-width", comment = "Width of view crime scene button in pixels")
    private final int viewCrimeSceneButtonWidth;

    @ConfigValue(fieldName = "close-investigation-button-minimessage", comment = "Text for the close investigation button")
    private final String closeInvestigationButtonMiniMessage;

    @ConfigValue(fieldName = "close-investigation-button-width", comment = "Width of close investigation button in pixels")
    private final int closeInvestigationButtonWidth;

    @ConfigValue(fieldName = "close-investigation-button-tooltip-minimessage", comment = "Hover text on the solve button. Solving no longer asks for confirmation, so this is where it explains itself - say what it does and that it cannot be undone, before the click rather than after. Placeholders: %victim_name%, %investigation_id%, %suspect_count%, %clue_count%")
    private final String closeInvestigationButtonTooltipMiniMessage;

    @ConfigValue(fieldName = "drop-investigation-button-minimessage", comment = "Text for the button that hands the case back to the reports queue. Shown only to a detective on an open case.")
    private final String dropInvestigationButtonMiniMessage;

    @ConfigValue(fieldName = "drop-investigation-button-width", comment = "Width of the drop case button in pixels")
    private final int dropInvestigationButtonWidth;

    @ConfigValue(fieldName = "drop-investigation-button-tooltip-minimessage", comment = "Hover text on the drop button. Say what dropping costs, since it does not ask first. Placeholders: %victim_name%, %investigation_id%, %clue_count%, %suspect_count%")
    private final String dropInvestigationButtonTooltipMiniMessage;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to investigation list)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of back button in pixels")
    private final int backButtonWidth;

    public InvestigationDetailMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String viewCluesButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewCluesButtonWidth,
            @NotNull String viewSuspectsButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewSuspectsButtonWidth,
            @NotNull String viewCrimeSceneButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewCrimeSceneButtonWidth,
            @NotNull String closeInvestigationButtonMiniMessage,
            @Range(from = 1, to = 1024) int closeInvestigationButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationStatusMiniMessage,
                placeholders);
        this.viewCluesButtonMiniMessage = viewCluesButtonMiniMessage;
        this.viewCluesButtonWidth = viewCluesButtonWidth;
        this.viewSuspectsButtonMiniMessage = viewSuspectsButtonMiniMessage;
        this.viewSuspectsButtonWidth = viewSuspectsButtonWidth;
        this.viewCrimeSceneButtonMiniMessage = viewCrimeSceneButtonMiniMessage;
        this.viewCrimeSceneButtonWidth = viewCrimeSceneButtonWidth;
        this.closeInvestigationButtonMiniMessage = closeInvestigationButtonMiniMessage;
        this.closeInvestigationButtonWidth = closeInvestigationButtonWidth;
        this.closeInvestigationButtonTooltipMiniMessage = "";
        this.dropInvestigationButtonMiniMessage = "";
        this.dropInvestigationButtonWidth = 0;
        this.dropInvestigationButtonTooltipMiniMessage = "";
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
    }

    public InvestigationDetailMenuConfig(@NotNull GeneratedInvestigationDetailMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                placeholders
        );
        this.viewCluesButtonMiniMessage = config.getViewCluesButtonMiniMessage();
        this.viewCluesButtonWidth = config.getViewCluesButtonWidth();
        this.viewSuspectsButtonMiniMessage = config.getViewSuspectsButtonMiniMessage();
        this.viewSuspectsButtonWidth = config.getViewSuspectsButtonWidth();
        this.viewCrimeSceneButtonMiniMessage = config.getViewCrimeSceneButtonMiniMessage();
        this.viewCrimeSceneButtonWidth = config.getViewCrimeSceneButtonWidth();
        this.closeInvestigationButtonMiniMessage = config.getCloseInvestigationButtonMiniMessage();
        this.closeInvestigationButtonWidth = config.getCloseInvestigationButtonWidth();
        this.closeInvestigationButtonTooltipMiniMessage = config.getCloseInvestigationButtonTooltipMiniMessage();
        this.dropInvestigationButtonMiniMessage = config.getDropInvestigationButtonMiniMessage();
        this.dropInvestigationButtonWidth = config.getDropInvestigationButtonWidth();
        this.dropInvestigationButtonTooltipMiniMessage = config.getDropInvestigationButtonTooltipMiniMessage();
        this.backButtonMiniMessage = config.getBackButtonMiniMessage();
        this.backButtonWidth = config.getBackButtonWidth();
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_LABEL_WIDTH = 300;

    public @NotNull Component getViewCluesButton() {
        return MiniMessageUtil.parseOrPlain(viewCluesButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewCluesButtonWidth() {
        return viewCluesButtonWidth > 0 ? viewCluesButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getViewSuspectsButton() {
        return MiniMessageUtil.parseOrPlain(viewSuspectsButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewSuspectsButtonWidth() {
        return viewSuspectsButtonWidth > 0 ? viewSuspectsButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getViewCrimeSceneButton() {
        return MiniMessageUtil.parseOrPlain(viewCrimeSceneButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewCrimeSceneButtonWidth() {
        return viewCrimeSceneButtonWidth > 0 ? viewCrimeSceneButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getCloseInvestigationButton() {
        return MiniMessageUtil.parseOrPlain(closeInvestigationButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCloseInvestigationButtonWidth() {
        return closeInvestigationButtonWidth > 0 ? closeInvestigationButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    /**
     * Hover text for the solve button, or {@code null} when none is configured.
     * <p>
     * Nullable rather than empty: an empty component still draws a tooltip box, and a blank box
     * under the cursor reads as a bug rather than as no tooltip.
     */
    public @Nullable Component getCloseInvestigationButtonTooltip() {
        if (closeInvestigationButtonTooltipMiniMessage == null || closeInvestigationButtonTooltipMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(closeInvestigationButtonTooltipMiniMessage, placeholders);
    }

    public @NotNull Component getDropInvestigationButton() {
        return MiniMessageUtil.parseOrPlain(dropInvestigationButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getDropInvestigationButtonWidth() {
        return dropInvestigationButtonWidth > 0 ? dropInvestigationButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    /** Hover text for the drop button, or {@code null} when none is configured. */
    public @Nullable Component getDropInvestigationButtonTooltip() {
        if (dropInvestigationButtonTooltipMiniMessage == null || dropInvestigationButtonTooltipMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(dropInvestigationButtonTooltipMiniMessage, placeholders);
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth > 0 ? backButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

}

