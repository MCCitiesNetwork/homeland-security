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
 * Configuration for the investigation list menu.
 * Shows a list of all investigations with pagination support.
 * <p>
 * Available placeholders (inherited from InvestigationMenuConfig):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %investigation_status%} - The current status of the investigation</li>
 * </ul>
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 *   <li>{@code %investigation_count%} - Total number of investigations</li>
 * </ul>
 */
@Configurable(name = "GeneratedInvestigationListMenuConfig")
public class InvestigationListMenuConfig extends InvestigationMenuConfig {

    @ConfigValue(fieldName = "investigation-item-button-width", comment = "Width of investigation item buttons in pixels")
    private final int investigationItemButtonWidth;

    @ConfigValue(fieldName = "investigation-item-button-minimessage", comment = "Text for investigation item buttons. Placeholders: %investigation_title%, %investigation_status%")
    private final String investigationItemButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width", comment = "Width of next page button in pixels")
    private final int nextPageButtonWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width", comment = "Width of previous page button in pixels")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Page information text. Placeholders: %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "Width of page info text in pixels")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "no-investigations-minimessage", comment = "Message shown when there are no investigations")
    private final String noInvestigationsMiniMessage;

    public InvestigationListMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @Range(from = 1, to = 1024) int investigationDescriptionWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationDescriptionMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @Range(from = 1, to = 1024) int investigationItemButtonWidth,
            @NotNull String investigationItemButtonMiniMessage,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String pageInfoMiniMessage,
            @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String noInvestigationsMiniMessage,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth, investigationDescriptionWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationDescriptionMiniMessage, investigationStatusMiniMessage,
                placeholders);
        this.investigationItemButtonWidth = investigationItemButtonWidth;
        this.investigationItemButtonMiniMessage = investigationItemButtonMiniMessage;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.noInvestigationsMiniMessage = noInvestigationsMiniMessage;
    }

    public InvestigationListMenuConfig(@NotNull GeneratedInvestigationListMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationDescriptionWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationDescriptionMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                placeholders
        );
        this.investigationItemButtonWidth = config.getInvestigationItemButtonWidth();
        this.investigationItemButtonMiniMessage = config.getInvestigationItemButtonMiniMessage();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.nextPageButtonWidth = config.getNextPageButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.previousPageButtonWidth = config.getPreviousPageButtonWidth();
        this.pageInfoMiniMessage = config.getPageInfoMiniMessage();
        this.pageInfoWidth = config.getPageInfoWidth();
        this.noInvestigationsMiniMessage = config.getNoInvestigationsMiniMessage();
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_ITEM_WIDTH = 300;

    public @Range(from = 1, to = 1024) int getInvestigationItemButtonWidth() {
        return investigationItemButtonWidth > 0 ? investigationItemButtonWidth : DEFAULT_ITEM_WIDTH;
    }

    public @NotNull Component getInvestigationItemButton() {
        return MiniMessageUtil.parseOrPlain(investigationItemButtonMiniMessage, placeholders);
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

    public @NotNull Component getPageInfo() {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPageInfoWidth() {
        return pageInfoWidth > 0 ? pageInfoWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getNoInvestigationsMessage() {
        return MiniMessageUtil.parseOrPlain(noInvestigationsMiniMessage, placeholders);
    }

    @Contract(" -> new")
    public static @NotNull InvestigationListMenuConfig createTestConfig() {
        return new InvestigationListMenuConfig(
                400,                                              // investigationTitleWidth
                800,                                              // investigationDescriptionWidth
                "<gold>Investigations</gold>",                   // investigationMenuTitleMiniMessage
                "<yellow>%investigation_name%</yellow>",         // investigationNameMiniMessage
                "<gray>%investigation_description%</gray>",      // investigationDescriptionMiniMessage
                "<aqua>Status: %investigation_status%</aqua>",   // investigationStatusMiniMessage
                300,                                              // investigationItemButtonWidth
                "<white>%investigation_name%</white>",           // investigationItemButtonMiniMessage
                "<green>Next →</green>",                         // nextPageButtonMiniMessage
                100,                                              // nextPageButtonWidth
                "<green>← Previous</green>",                     // previousPageButtonMiniMessage
                100,                                              // previousPageButtonWidth
                "<gray>Page %current_page% of %total_pages%</gray>", // pageInfoMiniMessage
                200,                                              // pageInfoWidth
                "<red>No investigations found</red>",            // noInvestigationsMiniMessage
                Map.of()
        );
    }
}

