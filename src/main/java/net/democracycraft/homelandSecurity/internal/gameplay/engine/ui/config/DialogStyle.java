package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The colours, sizes and shared text every dialog uses, read from
 * {@code game-config/menu-config/dialog-style.yml}.
 * <p>
 * A value it cannot use is refused with a warning, and the shipped value is used in its place.
 * {@code DialogStyleTest} checks that every fallback here is the value the file ships with.
 */
public final class DialogStyle {

    private static final String LOG_PREFIX = "DialogStyle";

    private static final Pattern HEX_COLOUR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private static final String TOTAL_PAGES = "%total_pages%";
    private static final String CURRENT_PAGE = "%current_page%";

    private static final int MIN_WIDTH = 1;
    private static final int MAX_WIDTH = 1024;

    private static final int SHIPPED_BUTTON_WIDTH = 300;
    private static final int SHIPPED_BODY_WIDTH = 300;
    private static final int SHIPPED_LIST_PAGE_SIZE = 7;

    private final int buttonWidth;
    private final int bodyWidth;
    private final int listPageSize;
    private final @NotNull Component closeLabel;
    private final @NotNull Component cancelLabel;
    private final @NotNull Component backLabelPrefix;
    private final @NotNull Component previousPageLabel;
    private final @NotNull Component nextPageLabel;
    private final @NotNull Component applyLabel;
    private final @NotNull String pageInfo;
    private final @NotNull String pageInputLabel;
    private final @NotNull String badPageStatus;
    private final @NotNull Component loadingTitle;
    private final @NotNull Component loadingText;
    private final @NotNull Component loadFailedStatus;
    private final @NotNull Component actionFailedStatus;
    private final @NotNull Component notReadyStatus;
    private final @NotNull Component caseGoneStatus;
    private final @NotNull Map<StyleColour, TextColor> colours = new EnumMap<>(StyleColour.class);

    public DialogStyle(@NotNull DialogStyleSettings settings, @NotNull ComponentLogger logger) {
        this.buttonWidth = width("button-width", settings.buttonWidth(), SHIPPED_BUTTON_WIDTH, logger);
        this.bodyWidth = width("body-width", settings.bodyWidth(), SHIPPED_BODY_WIDTH, logger);
        this.listPageSize = pageSize(settings.listPageSize(), logger);
        this.closeLabel = parsed("close-label", settings.closeLabel(), "Close", logger);
        this.cancelLabel = parsed("cancel-label", settings.cancelLabel(), "Cancel", logger);
        this.backLabelPrefix = parsed("back-label-prefix", settings.backLabelPrefix(), "« Back to ", logger);
        this.previousPageLabel = parsed("previous-page-label", settings.previousPageLabel(), "« Previous", logger);
        this.nextPageLabel = parsed("next-page-label", settings.nextPageLabel(), "Next »", logger);
        this.applyLabel = parsed("apply-label", settings.applyLabel(), "Show", logger);
        this.pageInfo = template("page-info", settings.pageInfo(),
                "<gray>Page <white>%current_page%<gray> of <white>%total_pages%", logger);
        this.pageInputLabel = template("page-input-label", settings.pageInputLabel(),
                "Go to page <gray>(1-%total_pages%)", logger);
        this.badPageStatus = template("bad-page-status", settings.badPageStatus(),
                "Go to page: type a number from 1 to %total_pages%.", logger);
        this.loadingTitle = parsed("loading-title", settings.loadingTitle(), "Loading", logger);
        this.loadingText = parsed("loading-text", settings.loadingText(), "<gray>Loading...", logger);
        this.loadFailedStatus = parsed("load-failed-status", settings.loadFailedStatus(),
                "That screen could not be loaded. Try again in a moment.", logger);
        this.actionFailedStatus = parsed("action-failed-status", settings.actionFailedStatus(),
                "That did not go through. Try again in a moment.", logger);
        this.notReadyStatus = parsed("not-ready-status", settings.notReadyStatus(),
                "That is still loading. Try again in a moment.", logger);
        this.caseGoneStatus = parsed("case-gone-status", settings.caseGoneStatus(),
                "That case is no longer on the server.", logger);
        for (StyleColour which : StyleColour.values()) {
            colours.put(which, colour(which, settings, logger));
        }
    }

    /** The width of every dialog button, in pixels. */
    public @Range(from = MIN_WIDTH, to = MAX_WIDTH) int buttonWidth() {
        return buttonWidth;
    }

    /** The width of every dialog body, in pixels. */
    public @Range(from = MIN_WIDTH, to = MAX_WIDTH) int bodyWidth() {
        return bodyWidth;
    }

    /** How many rows a list shows on one page. At least 1. */
    public @Range(from = 1, to = Integer.MAX_VALUE) int listPageSize() {
        return listPageSize;
    }

    /** The colour for one use. */
    public @NotNull TextColor colour(@NotNull StyleColour which) {
        return colours.get(which);
    }

    /** The exit button of a screen with nothing under it. */
    public @NotNull Component closeLabel() {
        return closeLabel;
    }

    /** The exit button of a confirmation. */
    public @NotNull Component cancelLabel() {
        return cancelLabel;
    }

    /** The start of a Back button. The name of the screen it goes back to follows it. */
    public @NotNull Component backLabelPrefix() {
        return backLabelPrefix;
    }

    /** The button to a list's previous page. */
    public @NotNull Component previousPageLabel() {
        return previousPageLabel;
    }

    /** The button to a list's next page. */
    public @NotNull Component nextPageLabel() {
        return nextPageLabel;
    }

    /** The button that shows a list with what was typed and chosen. */
    public @NotNull Component applyLabel() {
        return applyLabel;
    }

    /** The line naming the page a list is on, for a list of more than one page. */
    public @NotNull Component pageInfo(int page, int pages) {
        return MiniMessageUtil.parseOrPlain(pageInfo,
                Map.of(CURRENT_PAGE, String.valueOf(page), TOTAL_PAGES, String.valueOf(pages)));
    }

    /** The label of a list's go-to-page box. */
    public @NotNull Component pageInputLabel(int pages) {
        return MiniMessageUtil.parseOrPlain(pageInputLabel, Map.of(TOTAL_PAGES, String.valueOf(pages)));
    }

    /** The status line for a go-to-page box that does not hold a page of the list. */
    public @NotNull Component badPageStatus(int pages) {
        return MiniMessageUtil.parseOrPlain(badPageStatus, Map.of(TOTAL_PAGES, String.valueOf(pages)));
    }

    /** The title of the screen shown while another one loads. */
    public @NotNull Component loadingTitle() {
        return loadingTitle;
    }

    /** The body of the screen shown while another one loads. */
    public @NotNull Component loadingText() {
        return loadingText;
    }

    /** The status line when a screen could not be loaded. */
    public @NotNull Component loadFailedStatus() {
        return loadFailedStatus;
    }

    /** The status line when a confirmed action failed with an error. */
    public @NotNull Component actionFailedStatus() {
        return actionFailedStatus;
    }

    /** The status line when what a button needs has not finished loading since the server started. */
    public @NotNull Component notReadyStatus() {
        return notReadyStatus;
    }

    /** The status line when a row's case has left play since the screen was drawn. */
    public @NotNull Component caseGoneStatus() {
        return caseGoneStatus;
    }

    private static int width(@NotNull String key, int configured, int shipped, @NotNull ComponentLogger logger) {
        if (configured >= MIN_WIDTH && configured <= MAX_WIDTH) {
            return configured;
        }
        refuse(key, configured, shipped, "Write a width from 1 to 1024", logger);
        return shipped;
    }

    private static int pageSize(int configured, @NotNull ComponentLogger logger) {
        if (configured >= 1) {
            return configured;
        }
        refuse("list-page-size", configured, SHIPPED_LIST_PAGE_SIZE, "Write a whole number of 1 or more", logger);
        return SHIPPED_LIST_PAGE_SIZE;
    }

    private static @NotNull Component parsed(
            @NotNull String key, @Nullable String configured, @NotNull String shipped, @NotNull ComponentLogger logger) {
        return MiniMessageUtil.parseOrPlain(template(key, configured, shipped, logger));
    }

    private static @NotNull String template(
            @NotNull String key, @Nullable String configured, @NotNull String shipped, @NotNull ComponentLogger logger) {
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        refuse(key, configured, shipped, "Write the text to show", logger);
        return shipped;
    }

    private static @NotNull TextColor colour(
            @NotNull StyleColour which, @NotNull DialogStyleSettings settings, @NotNull ComponentLogger logger) {
        String configured = which.configured(settings);
        if (configured != null && HEX_COLOUR.matcher(configured.trim()).matches()) {
            return TextColor.fromHexString(configured.trim());
        }
        refuse(which.key(), configured, which.shipped(), "Write a hex colour like #00AAFF", logger);
        return TextColor.fromHexString(which.shipped());
    }

    private static void refuse(
            @NotNull String key, @Nullable Object value, @NotNull Object shipped, @NotNull String fix,
            @NotNull ComponentLogger logger) {
        StyledLog.entry(LOG_PREFIX, "dialog-style.yml has a value it cannot use. The shipped value is used instead.")
                .field("key", key)
                .field("value", value)
                .field("using", shipped)
                .field("fix", fix)
                .warn(logger);
    }
}
