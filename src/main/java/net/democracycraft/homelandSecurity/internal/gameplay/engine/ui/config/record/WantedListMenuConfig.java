package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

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
public class WantedListMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;

    /** Used when {@code charges-max-lines} is absent or nonsense. */
    private static final int DEFAULT_CHARGES_MAX_LINES = 8;

    private final String menuTitleMiniMessage;

    private final String pageInfoMiniMessage;

    private final int pageInfoWidth;

    private final String wantedEntryMiniMessage;

    private final int wantedEntryWidth;

    private final String noWantedMiniMessage;

    private final String previousPageButtonMiniMessage;

    private final int previousPageButtonWidth;

    private final String nextPageButtonMiniMessage;

    private final int nextPageButtonWidth;

    private final String chargesHeaderMiniMessage;

    private final String chargesLineMiniMessage;

    private final String chargesEmptyMiniMessage;

    private final String chargesMoreMiniMessage;

    private final String trackHintMiniMessage;

    private final String cancelTrackHintMiniMessage;

    private final String offlineHintMiniMessage;

    private final int chargesMaxLines;

    /** Set only on the copy a group list uses; null means the hub's own title. */
    private final Component titleOverride;

    private final @NotNull Map<String, String> placeholders;


    private final String onlineButtonMiniMessage;

    private final String offlineButtonMiniMessage;

    private final String allButtonMiniMessage;

    private final String onlineTitleMiniMessage;

    private final String offlineTitleMiniMessage;

    private final String allTitleMiniMessage;

    private final String nothingMiniMessage;

    private final String backButtonMiniMessage;

    private final String closeButtonMiniMessage;
    private final int groupButtonWidth;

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
    public WantedListMenuConfig(@NotNull WantedListMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.pageInfoMiniMessage(),
                settings.pageInfoWidth(),
                settings.wantedEntryMiniMessage(),
                settings.wantedEntryWidth(),
                settings.noWantedMiniMessage(),
                settings.previousPageButtonMiniMessage(),
                settings.previousPageButtonWidth(),
                settings.nextPageButtonMiniMessage(),
                settings.nextPageButtonWidth(),
                settings.onlineButtonMiniMessage(),
                settings.offlineButtonMiniMessage(),
                settings.allButtonMiniMessage(),
                settings.onlineTitleMiniMessage(),
                settings.offlineTitleMiniMessage(),
                settings.allTitleMiniMessage(),
                settings.nothingMiniMessage(),
                settings.backButtonMiniMessage(),
                settings.closeButtonMiniMessage(),
                settings.groupButtonWidth(),
                settings.closeButtonWidth(),
                settings.chargesHeaderMiniMessage(),
                settings.chargesLineMiniMessage(),
                settings.chargesEmptyMiniMessage(),
                settings.chargesMoreMiniMessage(),
                settings.trackHintMiniMessage(),
                settings.cancelTrackHintMiniMessage(),
                settings.offlineHintMiniMessage(),
                settings.chargesMaxLines(),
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
