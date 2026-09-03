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
@Configurable(name = "GeneratedWantedLevelHistoryMenuConfig")
    public class WantedLevelHistoryMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %player_name%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "menu-title-width", comment = "Width of the menu title in pixels")
    private final int menuTitleWidth;



    @ConfigValue(fieldName = "no-history-message-minimessage", comment = "Shown in place of the list when this player has no wanted level history at all.")
    private final String noHistoryMessageMiniMessage;

    @ConfigValue(fieldName = "history-entry-minimessage", comment = "One outstanding award: what it was for and what it is worth, which is what tells two of them apart. When it was filed, who filed it and the case behind it are on the screen the row opens - the row's job is to be picked, not to be read instead. Placeholders: %reason%, %points%, %date%, %wanted_level%, %previous_wanted_level%, %officer%, %investigation%, %metadata% (the note recorded with the change, already labelled, e.g. Victim: Steve)")
    private final String historyEntryMiniMessage;

    @ConfigValue(fieldName = "history-entry-width", comment = "Width of each history entry button in pixels")
    private final int historyEntryWidth;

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

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to criminal record)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
    private final int backButtonWidth;

    @ConfigValue(fieldName = "track-button-minimessage", comment = "Text for the tracking toggle, shown only to police officers. Placeholders: %player_name%")
    private final String trackButtonMiniMessage;

    @ConfigValue(fieldName = "cancel-track-button-minimessage", comment = "Text of the same button while you are already following this player, where the click calls the hunt off rather than starting one. Placeholders: %player_name%. Blank falls back to the track text.")
    private final String cancelTrackButtonMiniMessage;

    @ConfigValue(fieldName = "track-button-width", comment = "Width of the track button in pixels")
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

    public WantedLevelHistoryMenuConfig(@NotNull GeneratedWantedLevelHistoryMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getMenuTitleWidth(),
                config.getNoHistoryMessageMiniMessage(),
                config.getHistoryEntryMiniMessage(),
                config.getHistoryEntryWidth(),
                config.getPageInfoMiniMessage(),
                config.getPageInfoWidth(),
                config.getPreviousPageButtonMiniMessage(),
                config.getPreviousPageButtonWidth(),
                config.getNextPageButtonMiniMessage(),
                config.getNextPageButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                config.getTrackButtonMiniMessage(),
                config.getCancelTrackButtonMiniMessage(),
                config.getTrackButtonWidth(),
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
