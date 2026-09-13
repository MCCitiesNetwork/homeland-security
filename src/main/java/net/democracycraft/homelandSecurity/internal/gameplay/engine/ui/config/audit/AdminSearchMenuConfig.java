package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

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
public class AdminSearchMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final String playerInputLabelMiniMessage;

    private final int playerInputWidth;

    private final int playerInputMaxLength;

    private final String typeInputLabelMiniMessage;

    private final int typeInputWidth;

    private final String typeSuspectLabelMiniMessage;

    private final String typeVictimLabelMiniMessage;

    private final String typeDetectiveLabelMiniMessage;

    private final String resolutionInputLabelMiniMessage;

    private final int resolutionInputWidth;

    private final String resolutionDefaultLabelMiniMessage;

    private final String resolutionSelfDefenceLabelMiniMessage;

    private final String searchButtonMiniMessage;

    private final int searchButtonWidth;

    private final String resultRowMiniMessage;

    private final int resultRowWidth;

    private final String noResultsMiniMessage;

    private final String pageInfoMiniMessage;

    private final int pageInfoWidth;

    private final String previousPageButtonMiniMessage;

    private final String nextPageButtonMiniMessage;

    private final int pageButtonWidth;

    private final String newSearchButtonMiniMessage;

    private final int newSearchButtonWidth;

    private final int itemsPerPage;

    protected final Map<String, String> placeholders;

    public AdminSearchMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String playerInputLabelMiniMessage, @Range(from = 1, to = 1024) int playerInputWidth, int playerInputMaxLength,
            @NotNull String typeInputLabelMiniMessage, @Range(from = 1, to = 1024) int typeInputWidth,
            @NotNull String typeSuspectLabelMiniMessage,
            @NotNull String typeVictimLabelMiniMessage,
            @NotNull String typeDetectiveLabelMiniMessage,
            @NotNull String resolutionInputLabelMiniMessage, @Range(from = 1, to = 1024) int resolutionInputWidth,
            @NotNull String resolutionDefaultLabelMiniMessage,
            @NotNull String resolutionSelfDefenceLabelMiniMessage,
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
        this.resolutionInputLabelMiniMessage = resolutionInputLabelMiniMessage;
        this.resolutionInputWidth = resolutionInputWidth;
        this.resolutionDefaultLabelMiniMessage = resolutionDefaultLabelMiniMessage;
        this.resolutionSelfDefenceLabelMiniMessage = resolutionSelfDefenceLabelMiniMessage;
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

    public AdminSearchMenuConfig(@NotNull AdminSearchMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.playerInputLabelMiniMessage(), settings.playerInputWidth(), settings.playerInputMaxLength(),
                settings.typeInputLabelMiniMessage(), settings.typeInputWidth(),
                settings.typeSuspectLabelMiniMessage(),
                settings.typeVictimLabelMiniMessage(),
                settings.typeDetectiveLabelMiniMessage(),
                settings.resolutionInputLabelMiniMessage(), settings.resolutionInputWidth(),
                settings.resolutionDefaultLabelMiniMessage(),
                settings.resolutionSelfDefenceLabelMiniMessage(),
                settings.searchButtonMiniMessage(), settings.searchButtonWidth(),
                settings.resultRowMiniMessage(), settings.resultRowWidth(),
                settings.noResultsMiniMessage(),
                settings.pageInfoMiniMessage(), settings.pageInfoWidth(),
                settings.previousPageButtonMiniMessage(),
                settings.nextPageButtonMiniMessage(),
                settings.pageButtonWidth(),
                settings.newSearchButtonMiniMessage(), settings.newSearchButtonWidth(),
                settings.itemsPerPage(),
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

    public @NotNull Component getResolutionInputLabel() {
        return MiniMessageUtil.parseOrPlain(resolutionInputLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getResolutionInputWidth() {
        return resolutionInputWidth;
    }

    public @NotNull Component getResolutionDefaultLabel() {
        return MiniMessageUtil.parseOrPlain(resolutionDefaultLabelMiniMessage, placeholders);
    }

    public @NotNull Component getResolutionSelfDefenceLabel() {
        return MiniMessageUtil.parseOrPlain(resolutionSelfDefenceLabelMiniMessage, placeholders);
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
    public String getResolutionInputLabelMiniMessage() { return resolutionInputLabelMiniMessage; }
    public String getResolutionDefaultLabelMiniMessage() { return resolutionDefaultLabelMiniMessage; }
    public String getResolutionSelfDefenceLabelMiniMessage() { return resolutionSelfDefenceLabelMiniMessage; }
    public String getSearchButtonMiniMessage() { return searchButtonMiniMessage; }
    public String getNoResultsMiniMessage() { return noResultsMiniMessage; }
    public String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public String getNewSearchButtonMiniMessage() { return newSearchButtonMiniMessage; }
}
