package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the wanted level history menu, in one of its two views: the charges a player
 * still answers for, or the ones they no longer do. The view picks the title, the empty message and
 * the row template; everything else is shared.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %player_name%} - The name of the criminal player</li>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 * </ul>
 * <p>
 * Each row is one charge, rendered with the placeholders and the status fragment of
 * {@code WantedEntryPlaceholders}.
 */
public class WantedLevelHistoryMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final int menuTitleWidth;



    private final String noHistoryMessageMiniMessage;

    private final String historyEntryMiniMessage;

    private final int historyEntryWidth;

    private final String pageInfoMiniMessage;

    private final int pageInfoWidth;

    private final String previousPageButtonMiniMessage;

    private final int previousPageButtonWidth;

    private final String nextPageButtonMiniMessage;

    private final int nextPageButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    private final String trackButtonMiniMessage;

    private final String cancelTrackButtonMiniMessage;

    private final int trackButtonWidth;

    private final String switchButtonMiniMessage;

    private final int switchButtonWidth;

    protected final Map<String, String> placeholders;

    public WantedLevelHistoryMenuConfig(
            @NotNull String menuTitleMiniMessage, @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String noHistoryMessageMiniMessage,
            @NotNull String historyEntryMiniMessage, @Range(from = 1, to = 1024) int historyEntryWidth,
            @NotNull String pageInfoMiniMessage, @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String previousPageButtonMiniMessage, @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String nextPageButtonMiniMessage, @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String trackButtonMiniMessage, @NotNull String cancelTrackButtonMiniMessage, @Range(from = 1, to = 1024) int trackButtonWidth,
            @NotNull String switchButtonMiniMessage, @Range(from = 1, to = 1024) int switchButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.menuTitleWidth = menuTitleWidth;
        this.noHistoryMessageMiniMessage = noHistoryMessageMiniMessage;
        this.historyEntryMiniMessage = historyEntryMiniMessage;
        this.historyEntryWidth = historyEntryWidth;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.trackButtonMiniMessage = trackButtonMiniMessage;
        this.cancelTrackButtonMiniMessage = cancelTrackButtonMiniMessage;
        this.trackButtonWidth = trackButtonWidth;
        this.switchButtonMiniMessage = switchButtonMiniMessage;
        this.switchButtonWidth = switchButtonWidth;
        this.placeholders = placeholders;
    }

    /**
     * Builds the config for one view.
     *
     * @param past true for the charges the player no longer answers for, false for the outstanding ones
     */
    public WantedLevelHistoryMenuConfig(
            @NotNull WantedLevelHistoryMenuSettings settings, @NotNull Map<String, String> placeholders, boolean past) {
        this(
                past ? settings.pastMenuTitleMiniMessage() : settings.menuTitleMiniMessage(),
                settings.menuTitleWidth(),
                past ? settings.noPastMessageMiniMessage() : settings.noHistoryMessageMiniMessage(),
                past ? settings.pastEntryMiniMessage() : settings.historyEntryMiniMessage(),
                settings.historyEntryWidth(),
                settings.pageInfoMiniMessage(),
                settings.pageInfoWidth(),
                settings.previousPageButtonMiniMessage(),
                settings.previousPageButtonWidth(),
                settings.nextPageButtonMiniMessage(),
                settings.nextPageButtonWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                settings.trackButtonMiniMessage(),
                settings.cancelTrackButtonMiniMessage(),
                settings.trackButtonWidth(),
                // The button leads to the other view, so it names that one.
                past ? settings.outstandingButtonMiniMessage() : settings.pastButtonMiniMessage(),
                settings.switchButtonWidth(),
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



    public @NotNull Component getNoHistoryMessage() {
        return MiniMessageUtil.parseOrPlain(noHistoryMessageMiniMessage, placeholders);
    }

    /**
     * Renders one row, merging the menu-level placeholders with the charge's own, and composing the
     * charge's configured fragments - its status line - in before parsing.
     */
    public @NotNull Component getHistoryEntry(
            @NotNull Map<String, String> entryPlaceholders, @NotNull Map<String, String> fragments) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(entryPlaceholders);
        return MiniMessageUtil.parseOrPlain(MiniMessageUtil.composeTemplate(historyEntryMiniMessage, fragments), merged);
    }

    public @Range(from = 1, to = 1024) int getHistoryEntryWidth() {
        return historyEntryWidth;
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

    public @NotNull Component getTrackButton() {
        return MiniMessageUtil.parseOrPlain(trackButtonMiniMessage, placeholders);
    }

    /**
     * The button's text while this officer is already following this player, where the click means
     * cancel. Falls back to the track text when blank, so the button never goes wordless.
     */
    public @NotNull Component getCancelTrackButton() {
        if (cancelTrackButtonMiniMessage == null || cancelTrackButtonMiniMessage.isBlank()) {
            return getTrackButton();
        }
        return MiniMessageUtil.parseOrPlain(cancelTrackButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getTrackButtonWidth() {
        return trackButtonWidth;
    }

    /** The button that switches to the other view, named for where it leads. */
    public @NotNull Component getSwitchButton() {
        return MiniMessageUtil.parseOrPlain(switchButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSwitchButtonWidth() {
        return switchButtonWidth;
    }
}
