package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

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
public class RecordInvestigationListMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final int menuTitleWidth;

    private final String playerNameMiniMessage;

    private final int playerNameWidth;

    private final String noInvestigationsMessageMiniMessage;

    private final String investigationEntryMiniMessage;

    private final int investigationEntryWidth;

    private final String pageInfoMiniMessage;

    private final int pageInfoWidth;

    private final String previousPageButtonMiniMessage;

    private final int previousPageButtonWidth;

    private final String nextPageButtonMiniMessage;

    private final int nextPageButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    public RecordInvestigationListMenuConfig(
            @NotNull String menuTitleMiniMessage, @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String playerNameMiniMessage, @Range(from = 1, to = 1024) int playerNameWidth,
            @NotNull String noInvestigationsMessageMiniMessage,
            @NotNull String investigationEntryMiniMessage,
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
        this.investigationEntryMiniMessage = investigationEntryMiniMessage;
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

    public RecordInvestigationListMenuConfig(
            @NotNull RecordInvestigationListMenuSettings settings,
            @NotNull Map<String, String> placeholders
    ) {
        this(
                settings.menuTitleMiniMessage(),
                settings.menuTitleWidth(),
                settings.playerNameMiniMessage(),
                settings.playerNameWidth(),
                settings.noInvestigationsMessageMiniMessage(),
                settings.investigationEntryMiniMessage(),
                settings.investigationEntryWidth(),
                settings.pageInfoMiniMessage(),
                settings.pageInfoWidth(),
                settings.previousPageButtonMiniMessage(),
                settings.previousPageButtonWidth(),
                settings.nextPageButtonMiniMessage(),
                settings.nextPageButtonWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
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
    public String getInvestigationEntryMiniMessage() { return investigationEntryMiniMessage; }
    public String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public String getPlayerNameMiniMessage() { return playerNameMiniMessage; }
    public String getNoInvestigationsMessageMiniMessage() { return noInvestigationsMessageMiniMessage; }
    public String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public String getBackButtonMiniMessage() { return backButtonMiniMessage; }

}
