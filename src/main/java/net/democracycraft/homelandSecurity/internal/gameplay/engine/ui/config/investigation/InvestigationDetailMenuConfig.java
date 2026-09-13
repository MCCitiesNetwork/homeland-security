package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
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
public class InvestigationDetailMenuConfig extends InvestigationMenuConfig {

    private final String viewCluesButtonMiniMessage;

    private final int viewCluesButtonWidth;

    private final String viewSuspectsButtonMiniMessage;

    private final int viewSuspectsButtonWidth;

    private final String viewCrimeSceneButtonMiniMessage;

    private final int viewCrimeSceneButtonWidth;

    private final String closeInvestigationButtonMiniMessage;

    private final int closeInvestigationButtonWidth;

    private final String closeInvestigationButtonTooltipMiniMessage;

    private final String dropInvestigationButtonMiniMessage;

    private final int dropInvestigationButtonWidth;

    private final String dropInvestigationButtonTooltipMiniMessage;

    private final String backButtonMiniMessage;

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

    public InvestigationDetailMenuConfig(@NotNull InvestigationDetailMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(
                settings.investigationTitleWidth(),
                settings.investigationMenuTitleMiniMessage(),
                settings.investigationNameMiniMessage(),
                settings.investigationStatusMiniMessage(),
                placeholders
        );
        this.viewCluesButtonMiniMessage = settings.viewCluesButtonMiniMessage();
        this.viewCluesButtonWidth = settings.viewCluesButtonWidth();
        this.viewSuspectsButtonMiniMessage = settings.viewSuspectsButtonMiniMessage();
        this.viewSuspectsButtonWidth = settings.viewSuspectsButtonWidth();
        this.viewCrimeSceneButtonMiniMessage = settings.viewCrimeSceneButtonMiniMessage();
        this.viewCrimeSceneButtonWidth = settings.viewCrimeSceneButtonWidth();
        this.closeInvestigationButtonMiniMessage = settings.closeInvestigationButtonMiniMessage();
        this.closeInvestigationButtonWidth = settings.closeInvestigationButtonWidth();
        this.closeInvestigationButtonTooltipMiniMessage = settings.closeInvestigationButtonTooltipMiniMessage();
        this.dropInvestigationButtonMiniMessage = settings.dropInvestigationButtonMiniMessage();
        this.dropInvestigationButtonWidth = settings.dropInvestigationButtonWidth();
        this.dropInvestigationButtonTooltipMiniMessage = settings.dropInvestigationButtonTooltipMiniMessage();
        this.backButtonMiniMessage = settings.backButtonMiniMessage();
        this.backButtonWidth = settings.backButtonWidth();
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;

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

