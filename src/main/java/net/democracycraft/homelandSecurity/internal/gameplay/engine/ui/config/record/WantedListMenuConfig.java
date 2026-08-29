package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the wanted list: every player currently carrying a wanted level.
 * <p>
 * Screen-wide placeholders, pre-bound when the config is built:
 * <ul>
 *   <li>{@code %current_page%}, {@code %total_pages%} - pagination</li>
 *   <li>{@code %wanted_count%} - how many players are wanted in total</li>
 * </ul>
 * Each row additionally resolves {@code %player_name%} and {@code %wanted_level%} for the player it
 * shows, so the level can be part of the button itself rather than a separate line.
 */
@Configurable(name = "GeneratedWantedListMenuConfig")
public class WantedListMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the wanted list (MiniMessage). Placeholders: %wanted_count%, %current_page%, %total_pages%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Line above the list (MiniMessage). Placeholders: %wanted_count%, %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "Width of the page info line (1-1024)")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "wanted-entry-minimessage", comment = "One row per wanted player, clicking it opens their wanted history (MiniMessage). Placeholders: %player_name%, %wanted_level%")
    private final String wantedEntryMiniMessage;

    @ConfigValue(fieldName = "wanted-entry-width", comment = "Width of each wanted row (1-1024)")
    private final int wantedEntryWidth;

    @ConfigValue(fieldName = "no-wanted-minimessage", comment = "Row shown when nobody is wanted (MiniMessage).")
    private final String noWantedMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Previous page button text (MiniMessage).")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width", comment = "Width of the previous page button (1-1024)")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Next page button text (MiniMessage).")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width", comment = "Width of the next page button (1-1024)")
    private final int nextPageButtonWidth;

    private final @NotNull Map<String, String> placeholders;

    public WantedListMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String pageInfoMiniMessage,
            int pageInfoWidth,
            @NotNull String wantedEntryMiniMessage,
            int wantedEntryWidth,
            @NotNull String noWantedMiniMessage,
            @NotNull String previousPageButtonMiniMessage,
            int previousPageButtonWidth,
            @NotNull String nextPageButtonMiniMessage,
            int nextPageButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.wantedEntryMiniMessage = wantedEntryMiniMessage;
        this.wantedEntryWidth = wantedEntryWidth;
        this.noWantedMiniMessage = noWantedMiniMessage;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.placeholders = Map.copyOf(placeholders);
    }

    /**
     * Adapter constructor pre-binding the placeholders shared by the whole screen.
     */
    public WantedListMenuConfig(@NotNull GeneratedWantedListMenuConfig generated, @NotNull Map<String, String> placeholders) {
        this(
                generated.getMenuTitleMiniMessage(),
                generated.getPageInfoMiniMessage(),
                generated.getPageInfoWidth(),
                generated.getWantedEntryMiniMessage(),
                generated.getWantedEntryWidth(),
                generated.getNoWantedMiniMessage(),
                generated.getPreviousPageButtonMiniMessage(),
                generated.getPreviousPageButtonWidth(),
                generated.getNextPageButtonMiniMessage(),
                generated.getNextPageButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getPageInfo() {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPageInfoWidth() {
        return clampWidth(pageInfoWidth);
    }

    /**
     * Renders one row, merging the screen placeholders with that player's own.
     *
     * @param rowPlaceholders {@code %player_name%} and {@code %wanted_level%} for this row
     */
    public @NotNull Component getWantedEntry(@NotNull Map<String, String> rowPlaceholders) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(rowPlaceholders);
        return MiniMessageUtil.parseOrPlain(wantedEntryMiniMessage, merged);
    }

    public @Range(from = 1, to = 1024) int getWantedEntryWidth() {
        return clampWidth(wantedEntryWidth);
    }

    public @NotNull Component getNoWanted() {
        return MiniMessageUtil.parseOrPlain(noWantedMiniMessage, placeholders);
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
        return clampWidth(previousPageButtonWidth);
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
        return clampWidth(nextPageButtonWidth);
    }

    private static @Range(from = 1, to = 1024) int clampWidth(int width) {
        return width >= 1 && width <= 1024 ? width : DEFAULT_WIDTH;
    }
}
