package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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

    /** Used when {@code charges-max-lines} is absent or nonsense. */
    private static final int DEFAULT_CHARGES_MAX_LINES = 8;

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the wanted list (MiniMessage). Placeholders: %wanted_count%, %current_page%, %total_pages%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Line above the list (MiniMessage). Placeholders: %wanted_count%, %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "Width of the page info line (1-1024)")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "wanted-entry-minimessage", comment = "One row per wanted player; clicking it starts tracking them (MiniMessage). Placeholders: %player_name%, %wanted_level%")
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

    @ConfigValue(fieldName = "charges-header-minimessage", comment = "Hover tooltip on a wanted row: what they are still wanted for, then what a click does. This is its first line. Placeholders: %player_name%, %wanted_level%. Blank drops the line.")
    private final String chargesHeaderMiniMessage;

    @ConfigValue(fieldName = "charges-line-minimessage", comment = "Body line listing what they are answering for (MiniMessage). Same placeholders as the header.")
    private final String chargesLineMiniMessage;

    @ConfigValue(fieldName = "charges-empty-minimessage", comment = "Tooltip line shown instead of the charge list when nothing is outstanding (MiniMessage).")
    private final String chargesEmptyMiniMessage;

    @ConfigValue(fieldName = "charges-more-minimessage", comment = "Tooltip line standing in for the charges past charges-max-lines (MiniMessage). Placeholder: %count%.")
    private final String chargesMoreMiniMessage;

    @ConfigValue(fieldName = "track-hint-minimessage", comment = "Closing line of the tooltip, telling the officer that a click starts a track (MiniMessage). Blank drops the line.")
    private final String trackHintMiniMessage;

    @ConfigValue(fieldName = "cancel-track-hint-minimessage", comment = "Tooltip line shown instead when this is the player the officer is already tracking, so the click cancels (MiniMessage).")
    private final String cancelTrackHintMiniMessage;

    @ConfigValue(fieldName = "offline-hint-minimessage", comment = "Tooltip line shown instead when the player is offline and cannot be tracked (MiniMessage).")
    private final String offlineHintMiniMessage;

    @ConfigValue(fieldName = "charges-max-lines", comment = "Most charges the tooltip lists before charges-more takes over. 0 or missing uses 8; a tooltip taller than the screen shows nothing useful.")
    private final int chargesMaxLines;

    /** Set only on the copy a group list uses; null means the hub's own title. */
    private final Component titleOverride;

    private final @NotNull Map<String, String> placeholders;


    @ConfigValue(fieldName = "online-button-minimessage", comment = "Hub button into the online list. Placeholders: %count%")
    private final String onlineButtonMiniMessage;

    @ConfigValue(fieldName = "offline-button-minimessage", comment = "Hub button into the offline list. Placeholders: %count%")
    private final String offlineButtonMiniMessage;

    @ConfigValue(fieldName = "all-button-minimessage", comment = "Hub button into the full list. Placeholders: %count%")
    private final String allButtonMiniMessage;

    @ConfigValue(fieldName = "online-title-minimessage", comment = "Title of the online list (MiniMessage). Placeholders: %count%")
    private final String onlineTitleMiniMessage;

    @ConfigValue(fieldName = "offline-title-minimessage", comment = "Title of the offline list. Placeholders: %count%")
    private final String offlineTitleMiniMessage;

    @ConfigValue(fieldName = "all-title-minimessage", comment = "Title of the full list. Placeholders: %count%")
    private final String allTitleMiniMessage;

    @ConfigValue(fieldName = "nothing-minimessage", comment = "Shown on the hub when nobody is wanted")
    private final String nothingMiniMessage;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Back button on a list")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-minimessage", comment = "Close button on the hub")
    private final String closeButtonMiniMessage;
    @ConfigValue(fieldName = "group-button-width", comment = "Width of a hub button, in pixels (1-1024).")
    private final int groupButtonWidth;

    @ConfigValue(fieldName = "close-button-width", comment = "Width of the back and close buttons")
    private final int closeButtonWidth;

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
            @NotNull String onlineButtonMiniMessage,
            @NotNull String offlineButtonMiniMessage,
            @NotNull String allButtonMiniMessage,
            @NotNull String onlineTitleMiniMessage,
            @NotNull String offlineTitleMiniMessage,
            @NotNull String allTitleMiniMessage,
            @NotNull String nothingMiniMessage,
            @NotNull String backButtonMiniMessage,
            @NotNull String closeButtonMiniMessage,
            int groupButtonWidth,
            int closeButtonWidth,
            @NotNull String chargesHeaderMiniMessage,
            @NotNull String chargesLineMiniMessage,
            @NotNull String chargesEmptyMiniMessage,
            @NotNull String chargesMoreMiniMessage,
            @NotNull String trackHintMiniMessage,
            @NotNull String cancelTrackHintMiniMessage,
            @NotNull String offlineHintMiniMessage,
            int chargesMaxLines,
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
        this.onlineButtonMiniMessage = onlineButtonMiniMessage;
        this.offlineButtonMiniMessage = offlineButtonMiniMessage;
        this.allButtonMiniMessage = allButtonMiniMessage;
        this.onlineTitleMiniMessage = onlineTitleMiniMessage;
        this.offlineTitleMiniMessage = offlineTitleMiniMessage;
        this.allTitleMiniMessage = allTitleMiniMessage;
        this.nothingMiniMessage = nothingMiniMessage;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.closeButtonMiniMessage = closeButtonMiniMessage;
        this.groupButtonWidth = groupButtonWidth;
        this.closeButtonWidth = closeButtonWidth;
        this.chargesHeaderMiniMessage = chargesHeaderMiniMessage;
        this.chargesLineMiniMessage = chargesLineMiniMessage;
        this.chargesEmptyMiniMessage = chargesEmptyMiniMessage;
        this.chargesMoreMiniMessage = chargesMoreMiniMessage;
        this.trackHintMiniMessage = trackHintMiniMessage;
        this.cancelTrackHintMiniMessage = cancelTrackHintMiniMessage;
        this.offlineHintMiniMessage = offlineHintMiniMessage;
        this.chargesMaxLines = chargesMaxLines;
        this.titleOverride = null;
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
                generated.getOnlineButtonMiniMessage(),
                generated.getOfflineButtonMiniMessage(),
                generated.getAllButtonMiniMessage(),
                generated.getOnlineTitleMiniMessage(),
                generated.getOfflineTitleMiniMessage(),
                generated.getAllTitleMiniMessage(),
                generated.getNothingMiniMessage(),
                generated.getBackButtonMiniMessage(),
                generated.getCloseButtonMiniMessage(),
                generated.getGroupButtonWidth(),
                generated.getCloseButtonWidth(),
                generated.getChargesHeaderMiniMessage(),
                generated.getChargesLineMiniMessage(),
                generated.getChargesEmptyMiniMessage(),
                generated.getChargesMoreMiniMessage(),
                generated.getTrackHintMiniMessage(),
                generated.getCancelTrackHintMiniMessage(),
                generated.getOfflineHintMiniMessage(),
                generated.getChargesMaxLines(),
                placeholders
        );
    }

    /**
     * The same text, titled for one group's list. A dialog takes its title from its config and
     * nowhere else, so a screen differing only in its heading needs a config that differs in that.
     */
    private WantedListMenuConfig(@NotNull WantedListMenuConfig source, @NotNull Component title) {
        this.menuTitleMiniMessage = source.menuTitleMiniMessage;
        this.pageInfoMiniMessage = source.pageInfoMiniMessage;
        this.pageInfoWidth = source.pageInfoWidth;
        this.wantedEntryMiniMessage = source.wantedEntryMiniMessage;
        this.wantedEntryWidth = source.wantedEntryWidth;
        this.noWantedMiniMessage = source.noWantedMiniMessage;
        this.previousPageButtonMiniMessage = source.previousPageButtonMiniMessage;
        this.previousPageButtonWidth = source.previousPageButtonWidth;
        this.nextPageButtonMiniMessage = source.nextPageButtonMiniMessage;
        this.nextPageButtonWidth = source.nextPageButtonWidth;
        this.onlineButtonMiniMessage = source.onlineButtonMiniMessage;
        this.offlineButtonMiniMessage = source.offlineButtonMiniMessage;
        this.allButtonMiniMessage = source.allButtonMiniMessage;
        this.onlineTitleMiniMessage = source.onlineTitleMiniMessage;
        this.offlineTitleMiniMessage = source.offlineTitleMiniMessage;
        this.allTitleMiniMessage = source.allTitleMiniMessage;
        this.nothingMiniMessage = source.nothingMiniMessage;
        this.backButtonMiniMessage = source.backButtonMiniMessage;
        this.closeButtonMiniMessage = source.closeButtonMiniMessage;
        this.chargesHeaderMiniMessage = source.chargesHeaderMiniMessage;
        this.chargesLineMiniMessage = source.chargesLineMiniMessage;
        this.chargesEmptyMiniMessage = source.chargesEmptyMiniMessage;
        this.chargesMoreMiniMessage = source.chargesMoreMiniMessage;
        this.trackHintMiniMessage = source.trackHintMiniMessage;
        this.cancelTrackHintMiniMessage = source.cancelTrackHintMiniMessage;
        this.offlineHintMiniMessage = source.offlineHintMiniMessage;
        this.chargesMaxLines = source.chargesMaxLines;

        this.groupButtonWidth = source.groupButtonWidth;
        this.closeButtonWidth = source.closeButtonWidth;
        this.placeholders = source.placeholders;
        this.titleOverride = title;
    }

    public @NotNull WantedListMenuConfig titled(@NotNull Component title) {
        return new WantedListMenuConfig(this, title);
    }

    @Override
    public @NotNull Component title() {
        return titleOverride != null
                ? titleOverride
                : MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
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

    /**
     * The hover tooltip of one row: what the player is still wanted for, then what a click does.
     * <p>
     * The charges are the entries filed since their last jailing - everything before that was
     * answered for by it - listed oldest first, one line each. A record with more of them than
     * {@code charges-max-lines} is cut and the rest counted, because a tooltip taller than the
     * screen shows the officer nothing.
     *
     * @param rowPlaceholders {@code %player_name%} and {@code %wanted_level%} for this row
     * @param charges         the outstanding reasons, oldest first
     * @param clickHint       the closing line, from {@link #getTrackHint}, {@link #getCancelTrackHint}
     *                        or {@link #getOfflineHint}
     */
    public @NotNull Component getChargesTooltip(
            @NotNull Map<String, String> rowPlaceholders,
            @NotNull List<String> charges,
            @Nullable Component clickHint
    ) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(rowPlaceholders);

        List<Component> lines = new ArrayList<>();

        Component header = parseOrNull(chargesHeaderMiniMessage, merged);
        if (header != null) {
            lines.add(header);
        }

        if (charges.isEmpty()) {
            Component empty = parseOrNull(chargesEmptyMiniMessage, merged);
            if (empty != null) {
                lines.add(empty);
            }
        } else {
            int limit = getChargesMaxLines();
            for (String reason : charges.subList(0, Math.min(limit, charges.size()))) {
                Map<String, String> lineValues = new HashMap<>(merged);
                // The reason is text somebody typed. It is bound as a placeholder value, never
                // concatenated into the template, so it cannot be read back as MiniMessage.
                lineValues.put("%reason%", reason);
                Component line = parseOrNull(chargesLineMiniMessage, lineValues);
                if (line != null) {
                    lines.add(line);
                }
            }

            int hidden = charges.size() - limit;
            if (hidden > 0) {
                Map<String, String> moreValues = new HashMap<>(merged);
                moreValues.put("%count%", String.valueOf(hidden));
                Component more = parseOrNull(chargesMoreMiniMessage, moreValues);
                if (more != null) {
                    lines.add(more);
                }
            }
        }

        if (clickHint != null) {
            lines.add(clickHint);
        }

        if (lines.isEmpty()) {
            return Component.empty();
        }

        Component tooltip = lines.getFirst();
        for (Component line : lines.subList(1, lines.size())) {
            tooltip = tooltip.append(Component.newline()).append(line);
        }
        return tooltip;
    }

    /** Most charges the tooltip lists; a missing key loads as 0, so the default lives here. */
    public int getChargesMaxLines() {
        return chargesMaxLines > 0 ? chargesMaxLines : DEFAULT_CHARGES_MAX_LINES;
    }

    public @Nullable Component getTrackHint(@NotNull Map<String, String> rowPlaceholders) {
        return parseRowOrNull(trackHintMiniMessage, rowPlaceholders);
    }

    public @Nullable Component getCancelTrackHint(@NotNull Map<String, String> rowPlaceholders) {
        return parseRowOrNull(cancelTrackHintMiniMessage, rowPlaceholders);
    }

    public @Nullable Component getOfflineHint(@NotNull Map<String, String> rowPlaceholders) {
        return parseRowOrNull(offlineHintMiniMessage, rowPlaceholders);
    }

    private @Nullable Component parseRowOrNull(@Nullable String template, @NotNull Map<String, String> rowPlaceholders) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(rowPlaceholders);
        return parseOrNull(template, merged);
    }

    /** Blank template = no line, so an admin drops a tooltip line by emptying its key. */
    private static @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> values) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(template, values);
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

    public @NotNull Component getOnlineButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(onlineButtonMiniMessage, placeholders);
    }

    public @NotNull Component getOfflineButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(offlineButtonMiniMessage, placeholders);
    }

    public @NotNull Component getAllButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(allButtonMiniMessage, placeholders);
    }

    public @NotNull Component getOnlineTitle(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(onlineTitleMiniMessage, placeholders);
    }

    public @NotNull Component getOfflineTitle(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(offlineTitleMiniMessage, placeholders);
    }

    public @NotNull Component getAllTitle(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(allTitleMiniMessage, placeholders);
    }

    public @NotNull Component getNothing() {
        return MiniMessageUtil.parseOrPlain(nothingMiniMessage);
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage);
    }

    public @NotNull Component getCloseButton() {
        return MiniMessageUtil.parseOrPlain(closeButtonMiniMessage);
    }

    public int getGroupButtonWidth() {
        return groupButtonWidth > 0 ? groupButtonWidth : 116;
    }

    public int getCloseButtonWidth() {
        return closeButtonWidth > 0 ? closeButtonWidth : 116;
    }

}
