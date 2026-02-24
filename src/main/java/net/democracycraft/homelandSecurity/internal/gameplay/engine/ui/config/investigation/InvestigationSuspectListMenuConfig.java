package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the investigation suspects list menu.
 * Shows all perpetrators/suspects associated with an investigation.
 * <p>
 * Available placeholders (inherited from InvestigationMenuConfig):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %investigation_status%} - The current status of the investigation</li>
 * </ul>
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %suspect_name%} - The name of the suspect (for suspect buttons)</li>
 *   <li>{@code %suspect_role%} - The role of the suspect in the investigation</li>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 *   <li>{@code %suspect_count%} - Total number of suspects</li>
 * </ul>
 */
@Configurable(name = "GeneratedInvestigationSuspectListMenuConfig")
public class InvestigationSuspectListMenuConfig extends InvestigationMenuConfig {

    @ConfigValue(fieldName = "suspect-item-button-minimessage", comment = "Text for suspect item buttons. Placeholders: %suspect_name%")
    private final String suspectItemButtonMiniMessage;

    @ConfigValue(fieldName = "suspect-item-button-width", comment = "Width of suspect item buttons in pixels")
    private final int suspectItemButtonWidth;

    @ConfigValue(fieldName = "suspect-role-label-minimessage", comment = "Label showing suspect role. Placeholders: %suspect_role%")
    private final String suspectRoleLabelMiniMessage;

    @ConfigValue(fieldName = "suspect-role-label-width", comment = "Width of suspect role label in pixels")
    private final int suspectRoleLabelWidth;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width", comment = "Width of next page button in pixels")
    private final int nextPageButtonWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width", comment = "Width of previous page button in pixels")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to investigation detail)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of back button in pixels")
    private final int backButtonWidth;

    @ConfigValue(fieldName = "no-suspects-minimessage", comment = "Message shown when there are no suspects")
    private final String noSuspectsMiniMessage;

    @ConfigValue(fieldName = "suspect-head-display-width", comment = "Width of suspect head display in pixels")
    private final int suspectHeadDisplayWidth;

    @ConfigValue(fieldName = "suspect-head-display-height", comment = "Height of suspect head display in pixels")
    private final int suspectHeadDisplayHeight;

    public InvestigationSuspectListMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @Range(from = 1, to = 1024) int investigationDescriptionWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationDescriptionMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String suspectItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int suspectItemButtonWidth,
            @NotNull String suspectRoleLabelMiniMessage,
            @Range(from = 1, to = 1024) int suspectRoleLabelWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String noSuspectsMiniMessage,
            @Range(from = 1, to = 256) int suspectHeadDisplayWidth,
            @Range(from = 1, to = 256) int suspectHeadDisplayHeight,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth, investigationDescriptionWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationDescriptionMiniMessage, investigationStatusMiniMessage,
                placeholders);
        this.suspectItemButtonMiniMessage = suspectItemButtonMiniMessage;
        this.suspectItemButtonWidth = suspectItemButtonWidth;
        this.suspectRoleLabelMiniMessage = suspectRoleLabelMiniMessage;
        this.suspectRoleLabelWidth = suspectRoleLabelWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.noSuspectsMiniMessage = noSuspectsMiniMessage;
        this.suspectHeadDisplayWidth = suspectHeadDisplayWidth;
        this.suspectHeadDisplayHeight = suspectHeadDisplayHeight;
    }

    public InvestigationSuspectListMenuConfig(@NotNull GeneratedInvestigationSuspectListMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationDescriptionWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationDescriptionMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                placeholders
        );
        this.suspectItemButtonMiniMessage = config.getSuspectItemButtonMiniMessage();
        this.suspectItemButtonWidth = config.getSuspectItemButtonWidth();
        this.suspectRoleLabelMiniMessage = config.getSuspectRoleLabelMiniMessage();
        this.suspectRoleLabelWidth = config.getSuspectRoleLabelWidth();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.nextPageButtonWidth = config.getNextPageButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.previousPageButtonWidth = config.getPreviousPageButtonWidth();
        this.backButtonMiniMessage = config.getBackButtonMiniMessage();
        this.backButtonWidth = config.getBackButtonWidth();
        this.noSuspectsMiniMessage = config.getNoSuspectsMiniMessage();
        this.suspectHeadDisplayWidth = config.getSuspectHeadDisplayWidth();
        this.suspectHeadDisplayHeight = config.getSuspectHeadDisplayHeight();
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_ITEM_WIDTH = 250;
    private static final int DEFAULT_HEAD_SIZE = 64;

    public @NotNull Component getSuspectItemButton() {
        return MiniMessageUtil.parseOrPlain(suspectItemButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSuspectItemButtonWidth() {
        return suspectItemButtonWidth > 0 ? suspectItemButtonWidth : DEFAULT_ITEM_WIDTH;
    }

    public @NotNull Component getSuspectRoleLabel() {
        return MiniMessageUtil.parseOrPlain(suspectRoleLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSuspectRoleLabelWidth() {
        return suspectRoleLabelWidth > 0 ? suspectRoleLabelWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
        return nextPageButtonWidth > 0 ? nextPageButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
        return previousPageButtonWidth > 0 ? previousPageButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth > 0 ? backButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getNoSuspectsMessage() {
        return MiniMessageUtil.parseOrPlain(noSuspectsMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 256) int getSuspectHeadDisplayWidth() {
        return suspectHeadDisplayWidth > 0 ? suspectHeadDisplayWidth : DEFAULT_HEAD_SIZE;
    }

    public @Range(from = 1, to = 256) int getSuspectHeadDisplayHeight() {
        return suspectHeadDisplayHeight > 0 ? suspectHeadDisplayHeight : DEFAULT_HEAD_SIZE;
    }

    @Contract(" -> new")
    public static @NotNull InvestigationSuspectListMenuConfig createTestConfig() {
        return new InvestigationSuspectListMenuConfig(
                400,                                              // investigationTitleWidth
                800,                                              // investigationDescriptionWidth
                "<gold>Investigation Suspects</gold>",           // investigationMenuTitleMiniMessage
                "<yellow>%investigation_name%</yellow>",         // investigationNameMiniMessage
                "<gray>%investigation_description%</gray>",      // investigationDescriptionMiniMessage
                "<aqua>Status: %investigation_status%</aqua>",   // investigationStatusMiniMessage
                "<white>%suspect_name%</white>",                 // suspectItemButtonMiniMessage
                300,                                              // suspectItemButtonWidth
                "<gray>Role: %suspect_role%</gray>",             // suspectRoleLabelMiniMessage
                200,                                              // suspectRoleLabelWidth
                "<green>Next →</green>",                         // nextPageButtonMiniMessage
                100,                                              // nextPageButtonWidth
                "<green>← Previous</green>",                     // previousPageButtonMiniMessage
                100,                                              // previousPageButtonWidth
                "<gray>← Back</gray>",                           // backButtonMiniMessage
                100,                                              // backButtonWidth
                "<red>No suspects found</red>",                  // noSuspectsMiniMessage
                20,                                               // suspectHeadDisplayWidth
                20,                                               // suspectHeadDisplayHeight
                Map.of()
        );
    }
}

