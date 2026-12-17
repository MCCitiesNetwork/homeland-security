package com.minecraftcitiesnetwork.homelandsecurity.dialog;

import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * The colours, sizes and shared text every dialog uses, read from
 * {@code game-config/menu-config/dialog-style.yml}.
 * <p>
 * A value it cannot use is refused with a warning, and the shipped value is used in its place.
 * {@code DialogStyleTest} checks that every fallback here is the value the file ships with.
 */
public final class DialogStyle {

    private static final @NotNull String LOG_PREFIX = "DialogStyle";
    private static final @NotNull String REFUSED =
            "dialog-style.yml has a value it cannot use. The shipped value is used instead.";

    private static final @NotNull Pattern HEX_COLOUR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private static final @NotNull String TOTAL_PAGES = "%total_pages%";
    private static final @NotNull String CURRENT_PAGE = "%current_page%";

    private static final int MIN_WIDTH = 1;
    private static final int MAX_WIDTH = 1024;

    private static final int SHIPPED_BUTTON_WIDTH = 200;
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
    private final @NotNull Logger logger;

    public DialogStyle(@NotNull DialogStyleSettings settings, @NotNull Logger logger) {
        this.logger = logger;
        this.buttonWidth = width("button-width-px", settings.buttonWidthPx(), SHIPPED_BUTTON_WIDTH, logger);
        this.bodyWidth = width("body-width", settings.bodyWidth(), SHIPPED_BODY_WIDTH, logger);
        this.listPageSize = pageSize(settings.listPageSize(), logger);
        this.closeLabel = parsed("close-label", settings, DialogStyleSettings::closeLabel, "Close", logger);
        this.cancelLabel = parsed("cancel-label", settings, DialogStyleSettings::cancelLabel, "Cancel", logger);
        this.backLabelPrefix = parsed("back-label-prefix", settings, DialogStyleSettings::backLabelPrefix, "« Back to ", logger);
        this.previousPageLabel = parsed("previous-page-label", settings, DialogStyleSettings::previousPageLabel, "« Previous", logger);
        this.nextPageLabel = parsed("next-page-label", settings, DialogStyleSettings::nextPageLabel, "Next »", logger);
        this.applyLabel = parsed("apply-label", settings, DialogStyleSettings::applyLabel, "Show", logger);
        this.pageInfo = template("page-info", settings, DialogStyleSettings::pageInfo,
                "<gray>Page <white>%current_page%<gray> of <white>%total_pages%", logger);
        this.pageInputLabel = template("page-input-label", settings, DialogStyleSettings::pageInputLabel,
                "Go to page <gray>(1-%total_pages%)", logger);
        this.badPageStatus = template("bad-page-status", settings, DialogStyleSettings::badPageStatus,
                "Go to page: type a number from 1 to %total_pages%.", logger);
        this.loadingTitle = parsed("loading-title", settings, DialogStyleSettings::loadingTitle, "Loading", logger);
        this.loadingText = parsed("loading-text", settings, DialogStyleSettings::loadingText, "<gray>Loading...", logger);
        this.loadFailedStatus = parsed("load-failed-status", settings, DialogStyleSettings::loadFailedStatus,
                "That screen could not be loaded. Try again in a moment.", logger);
        this.actionFailedStatus = parsed("action-failed-status", settings, DialogStyleSettings::actionFailedStatus,
                "That did not go through. Try again in a moment.", logger);
        this.notReadyStatus = parsed("not-ready-status", settings, DialogStyleSettings::notReadyStatus,
                "That is still loading. Try again in a moment.", logger);
        this.caseGoneStatus = parsed("case-gone-status", settings, DialogStyleSettings::caseGoneStatus,
                "That case is no longer on the server.", logger);
        for (StyleColour which : StyleColour.values()) {
            colours.put(which, colour(which, settings, logger));
        }
    }

    /** The plugin's logger, for what a dialog has to report. */
    public @NotNull Logger logger() {
        return logger;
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
    @SuppressWarnings("NullAway") // Every colour is set when the style is built.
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

    private static int width(@NotNull String key, int configured, int shipped, @NotNull Logger logger) {
        if (configured >= MIN_WIDTH && configured <= MAX_WIDTH) {
            return configured;
        }
        refuse(key, configured, shipped, "Write a width from 1 to 1024", logger);
        return shipped;
    }

    private static int pageSize(int configured, @NotNull Logger logger) {
        if (configured >= 1) {
            return configured;
        }
        refuse("list-page-size", configured, SHIPPED_LIST_PAGE_SIZE, "Write a whole number of 1 or more", logger);
        return SHIPPED_LIST_PAGE_SIZE;
    }

    private static @NotNull Component parsed(@NotNull String key, @NotNull DialogStyleSettings settings,
            @NotNull Function<DialogStyleSettings, String> setting, @NotNull String shipped,
            @NotNull Logger logger) {
        return MiniMessageUtil.parseOrPlain(template(key, settings, setting, shipped, logger));
    }

    /** The template {@code setting} reads, or {@code shipped} with a warning when it is blank. */
    private static @NotNull String template(@NotNull String key, @NotNull DialogStyleSettings settings,
            @NotNull Function<DialogStyleSettings, String> setting, @NotNull String shipped,
            @NotNull Logger logger) {
        String configured = setting.apply(settings);
        if (!configured.isBlank()) {
            return configured;
        }
        refuse(key, configured, shipped, "Write the text to show", logger);
        return shipped;
    }

    private static @NotNull TextColor colour(
            @NotNull StyleColour which, @NotNull DialogStyleSettings settings, @NotNull Logger logger) {
        String configured = which.configured(settings);
        TextColor colour = HEX_COLOUR.matcher(configured.trim()).matches() ? TextColor.fromHexString(configured.trim()) : null;
        if (colour != null) {
            return colour;
        }
        refuse(which.key(), configured, which.shipped(), "Write a hex colour like #00AAFF", logger);
        return Objects.requireNonNull(TextColor.fromHexString(which.shipped()), "a shipped colour is a hex colour");
    }

    private static void refuse(
            @NotNull String key, @NotNull Object value, @NotNull Object shipped, @NotNull String fix,
            @NotNull Logger logger) {
        warn(StyledLog.entry(LOG_PREFIX, REFUSED).field("key", key).field("value", value), shipped, fix, logger);
    }

    private static void warn(@NotNull StyledLog.Entry entry, @NotNull Object shipped, @NotNull String fix,
            @NotNull Logger logger) {
        entry.field("using", shipped)
                .field("fix", fix)
                .warn(logger);
    }
}
