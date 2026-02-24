package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the record investigation list menu.
 * Shows paginated list of investigations associated with a record.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %player_name%} - The name of the player whose record is being viewed</li>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 *   <li>{@code %investigation_count%} - Total number of investigations</li>
 * </ul>
 * <p>
 * Note: Investigation entry buttons are generated dynamically and display:
 * investigation title and status.
 */
@Configurable(name = "GeneratedRecordInvestigationListMenuConfig")
public class RecordInvestigationListMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %player_name%, %investigation_count%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "menu-title-width", comment = "Width of the menu title in pixels")
    private final int menuTitleWidth;

    @ConfigValue(fieldName = "player-name-minimessage", comment = "Label showing the player name. Placeholders: %player_name%")
    private final String playerNameMiniMessage;

    @ConfigValue(fieldName = "player-name-width", comment = "Width of the player name label in pixels")
    private final int playerNameWidth;

    @ConfigValue(fieldName = "no-investigations-message-minimessage", comment = "Message shown when there are no investigations")
    private final String noInvestigationsMessageMiniMessage;

    @ConfigValue(fieldName = "investigation-entry-width", comment = "Width of each investigation entry button in pixels")
    private final int investigationEntryWidth;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Page information text. Placeholders: %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "Width of the page info text in pixels")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width", comment = "Width of the previous page button in pixels")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width", comment = "Width of the next page button in pixels")
    private final int nextPageButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to parent record menu)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    public RecordInvestigationListMenuConfig(
            @NotNull String menuTitleMiniMessage, @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String playerNameMiniMessage, @Range(from = 1, to = 1024) int playerNameWidth,
            @NotNull String noInvestigationsMessageMiniMessage,
            @Range(from = 1, to = 1024) int investigationEntryWidth,
            @NotNull String pageInfoMiniMessage, @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String previousPageButtonMiniMessage, @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String nextPageButtonMiniMessage, @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.menuTitleWidth = menuTitleWidth;
        this.playerNameMiniMessage = playerNameMiniMessage;
        this.playerNameWidth = playerNameWidth;
        this.noInvestigationsMessageMiniMessage = noInvestigationsMessageMiniMessage;
        this.investigationEntryWidth = investigationEntryWidth;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = placeholders;
    }

    public RecordInvestigationListMenuConfig(@NotNull GeneratedRecordInvestigationListMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getMenuTitleWidth(),
                config.getPlayerNameMiniMessage(),
                config.getPlayerNameWidth(),
                config.getNoInvestigationsMessageMiniMessage(),
                config.getInvestigationEntryWidth(),
                config.getPageInfoMiniMessage(),
                config.getPageInfoWidth(),
                config.getPreviousPageButtonMiniMessage(),
                config.getPreviousPageButtonWidth(),
                config.getNextPageButtonMiniMessage(),
                config.getNextPageButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getMenuTitleWidth() {
        return menuTitleWidth;
    }

    public @NotNull Component getPlayerName() {
        return MiniMessageUtil.parseOrPlain(playerNameMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPlayerNameWidth() {
        return playerNameWidth;
    }

    public @NotNull Component getNoInvestigationsMessage() {
        return MiniMessageUtil.parseOrPlain(noInvestigationsMessageMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInvestigationEntryWidth() {
        return investigationEntryWidth;
    }

    public @NotNull Component getPageInfo() {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPageInfoWidth() {
        return pageInfoWidth;
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
        return previousPageButtonWidth;
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
        return nextPageButtonWidth;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }

    // Raw getters
    public String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public String getPlayerNameMiniMessage() { return playerNameMiniMessage; }
    public String getNoInvestigationsMessageMiniMessage() { return noInvestigationsMessageMiniMessage; }
    public String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public String getBackButtonMiniMessage() { return backButtonMiniMessage; }

    @Contract(" -> new")
    public static @NotNull RecordInvestigationListMenuConfig createTestConfig() {
        return new RecordInvestigationListMenuConfig(
                "<gold>Investigations</gold>", 200,
                "<white>Player: %player_name%</white>", 200,
                "<gray>No investigations found.</gray>",
                250,
                "<gray>Page %current_page% of %total_pages%</gray>", 150,
                "<gold>← Previous</gold>", 100,
                "<gold>Next →</gold>", 100,
                "<red>Back</red>", 80,
                new HashMap<>()
        );
    }
}
