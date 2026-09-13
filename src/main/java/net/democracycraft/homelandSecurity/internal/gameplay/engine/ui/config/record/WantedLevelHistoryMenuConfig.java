package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the wanted level history menu.
 * Shows paginated history of captures with wanted levels.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %player_name%} - The name of the criminal player</li>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 * </ul>
 * <p>
 * Note: History entry buttons are generated dynamically and display:
 * wanted level at capture, date of capture, and officer name.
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
        this.placeholders = placeholders;
    }

    public WantedLevelHistoryMenuConfig(@NotNull WantedLevelHistoryMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.menuTitleWidth(),
                settings.noHistoryMessageMiniMessage(),
                settings.historyEntryMiniMessage(),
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

    public @NotNull Component getHistoryEntry() {
        return MiniMessageUtil.parseOrPlain(historyEntryMiniMessage, placeholders);
    }

    /**
     * Renders one history entry row, merging the menu-level placeholders with the per-entry ones
     * ({@code %wanted_level%}, {@code %previous_wanted_level%}, {@code %date%}, {@code %officer%},
     * {@code %reason%}).
     */
    public @NotNull Component getHistoryEntry(@NotNull Map<String, String> entryPlaceholders) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(entryPlaceholders);
        return MiniMessageUtil.parseOrPlain(historyEntryMiniMessage, merged);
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

    // Getters for raw values
    public String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public String getNoHistoryMessageMiniMessage() { return noHistoryMessageMiniMessage; }
    public String getHistoryEntryMiniMessage() { return historyEntryMiniMessage; }
    public String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public String getBackButtonMiniMessage() { return backButtonMiniMessage; }
    public String getTrackButtonMiniMessage() { return trackButtonMiniMessage; }

}
