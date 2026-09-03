package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration shared by the admin investigation search input screen and its results list: the
 * text field, the search-type rotation, and the status-tinted result rows.
 */
@Configurable(name = "GeneratedAdminSearchMenuConfig")
public class AdminSearchMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the search screens. Placeholders: %type% (the current search type), %query% (the entered player, on the results screen)")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "player-input-label-minimessage", comment = "Label of the player text field. A name or a UUID is accepted.")
    private final String playerInputLabelMiniMessage;

    @ConfigValue(fieldName = "player-input-width", comment = "Width of the player text field in pixels")
    private final int playerInputWidth;

    @ConfigValue(fieldName = "player-input-max-length", comment = "Maximum characters of the player field")
    private final int playerInputMaxLength;

    @ConfigValue(fieldName = "type-input-label-minimessage", comment = "Label of the search-type option cycle")
    private final String typeInputLabelMiniMessage;

    @ConfigValue(fieldName = "type-input-width", comment = "Width of the type option cycle in pixels")
    private final int typeInputWidth;

    @ConfigValue(fieldName = "type-suspect-label-minimessage", comment = "Option label: search cases where the player is a suspect")
    private final String typeSuspectLabelMiniMessage;

    @ConfigValue(fieldName = "type-victim-label-minimessage", comment = "Option label: search cases where the player is the victim")
    private final String typeVictimLabelMiniMessage;

    @ConfigValue(fieldName = "type-detective-label-minimessage", comment = "Option label: search cases the player is a detective on")
    private final String typeDetectiveLabelMiniMessage;

    @ConfigValue(fieldName = "search-button-minimessage", comment = "The submit button that runs the search")
    private final String searchButtonMiniMessage;

    @ConfigValue(fieldName = "search-button-width", comment = "Width of the search button in pixels")
    private final int searchButtonWidth;

    @ConfigValue(fieldName = "result-row-minimessage", comment = "One result row, its name tinted with the status colour. Placeholders: %status_color%, %status% (styled), %title%, %reference% (literal)")
    private final String resultRowMiniMessage;

    @ConfigValue(fieldName = "result-row-width", comment = "Width of a result row in pixels")
    private final int resultRowWidth;

    @ConfigValue(fieldName = "no-results-minimessage", comment = "Shown when the search matched no cases")
    private final String noResultsMiniMessage;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Page information. Placeholders: %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "Width of the page info text in pixels")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "page-button-width", comment = "Width of a page button in pixels")
    private final int pageButtonWidth;

    @ConfigValue(fieldName = "new-search-button-minimessage", comment = "Button on the results screen that opens a fresh search input")
    private final String newSearchButtonMiniMessage;

    @ConfigValue(fieldName = "new-search-button-width", comment = "Width of the new search button in pixels")
    private final int newSearchButtonWidth;

    @ConfigValue(fieldName = "items-per-page", comment = "Result rows shown per page")
    private final int itemsPerPage;

    protected final Map<String, String> placeholders;

    public AdminSearchMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String playerInputLabelMiniMessage, @Range(from = 1, to = 1024) int playerInputWidth, int playerInputMaxLength,
            @NotNull String typeInputLabelMiniMessage, @Range(from = 1, to = 1024) int typeInputWidth,
            @NotNull String typeSuspectLabelMiniMessage,
            @NotNull String typeVictimLabelMiniMessage,
            @NotNull String typeDetectiveLabelMiniMessage,
            @NotNull String searchButtonMiniMessage, @Range(from = 1, to = 1024) int searchButtonWidth,
            @NotNull String resultRowMiniMessage, @Range(from = 1, to = 1024) int resultRowWidth,
            @NotNull String noResultsMiniMessage,
            @NotNull String pageInfoMiniMessage, @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String previousPageButtonMiniMessage,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int pageButtonWidth,
            @NotNull String newSearchButtonMiniMessage, @Range(from = 1, to = 1024) int newSearchButtonWidth,
            int itemsPerPage,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.playerInputLabelMiniMessage = playerInputLabelMiniMessage;
        this.playerInputWidth = playerInputWidth;
        this.playerInputMaxLength = playerInputMaxLength;
        this.typeInputLabelMiniMessage = typeInputLabelMiniMessage;
        this.typeInputWidth = typeInputWidth;
        this.typeSuspectLabelMiniMessage = typeSuspectLabelMiniMessage;
        this.typeVictimLabelMiniMessage = typeVictimLabelMiniMessage;
        this.typeDetectiveLabelMiniMessage = typeDetectiveLabelMiniMessage;
        this.searchButtonMiniMessage = searchButtonMiniMessage;
        this.searchButtonWidth = searchButtonWidth;
        this.resultRowMiniMessage = resultRowMiniMessage;
        this.resultRowWidth = resultRowWidth;
        this.noResultsMiniMessage = noResultsMiniMessage;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.pageButtonWidth = pageButtonWidth;
        this.newSearchButtonMiniMessage = newSearchButtonMiniMessage;
        this.newSearchButtonWidth = newSearchButtonWidth;
        this.itemsPerPage = itemsPerPage;
        this.placeholders = placeholders;
    }

    public AdminSearchMenuConfig(@NotNull GeneratedAdminSearchMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getPlayerInputLabelMiniMessage(), config.getPlayerInputWidth(), config.getPlayerInputMaxLength(),
                config.getTypeInputLabelMiniMessage(), config.getTypeInputWidth(),
                config.getTypeSuspectLabelMiniMessage(),
                config.getTypeVictimLabelMiniMessage(),
                config.getTypeDetectiveLabelMiniMessage(),
                config.getSearchButtonMiniMessage(), config.getSearchButtonWidth(),
                config.getResultRowMiniMessage(), config.getResultRowWidth(),
                config.getNoResultsMiniMessage(),
                config.getPageInfoMiniMessage(), config.getPageInfoWidth(),
                config.getPreviousPageButtonMiniMessage(),
                config.getNextPageButtonMiniMessage(),
                config.getPageButtonWidth(),
                config.getNewSearchButtonMiniMessage(), config.getNewSearchButtonWidth(),
                config.getItemsPerPage(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getPlayerInputLabel() {
        return MiniMessageUtil.parseOrPlain(playerInputLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPlayerInputWidth() {
        return playerInputWidth;
    }

    public int getPlayerInputMaxLength() {
        return Math.max(1, playerInputMaxLength);
    }

    public @NotNull Component getTypeInputLabel() {
        return MiniMessageUtil.parseOrPlain(typeInputLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getTypeInputWidth() {
        return typeInputWidth;
    }

    public @NotNull Component getTypeSuspectLabel() {
        return MiniMessageUtil.parseOrPlain(typeSuspectLabelMiniMessage, placeholders);
    }

    public @NotNull Component getTypeVictimLabel() {
        return MiniMessageUtil.parseOrPlain(typeVictimLabelMiniMessage, placeholders);
    }

    public @NotNull Component getTypeDetectiveLabel() {
        return MiniMessageUtil.parseOrPlain(typeDetectiveLabelMiniMessage, placeholders);
    }

    public @NotNull Component getSearchButton() {
        return MiniMessageUtil.parseOrPlain(searchButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSearchButtonWidth() {
        return searchButtonWidth;
    }

    public @NotNull String getResultRowMiniMessage() {
        return resultRowMiniMessage;
    }

    public @Range(from = 1, to = 1024) int getResultRowWidth() {
        return resultRowWidth;
    }

    public @NotNull Component getNoResults() {
        return MiniMessageUtil.parseOrPlain(noResultsMiniMessage, placeholders);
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

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPageButtonWidth() {
        return pageButtonWidth;
    }

    public @NotNull Component getNewSearchButton() {
        return MiniMessageUtil.parseOrPlain(newSearchButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNewSearchButtonWidth() {
        return newSearchButtonWidth;
    }

    public int getItemsPerPage() {
        return Math.max(1, itemsPerPage);
    }

    public String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public String getPlayerInputLabelMiniMessage() { return playerInputLabelMiniMessage; }
    public String getTypeInputLabelMiniMessage() { return typeInputLabelMiniMessage; }
    public String getTypeSuspectLabelMiniMessage() { return typeSuspectLabelMiniMessage; }
    public String getTypeVictimLabelMiniMessage() { return typeVictimLabelMiniMessage; }
    public String getTypeDetectiveLabelMiniMessage() { return typeDetectiveLabelMiniMessage; }
    public String getSearchButtonMiniMessage() { return searchButtonMiniMessage; }
    public String getNoResultsMiniMessage() { return noResultsMiniMessage; }
    public String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public String getNewSearchButtonMiniMessage() { return newSearchButtonMiniMessage; }
}
