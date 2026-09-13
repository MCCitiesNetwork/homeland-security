package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the investigation clues list menu.
 * Shows all clues associated with an investigation.
 * <p>
 * Available placeholders (inherited from InvestigationMenuConfig):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %investigation_status%} - The current status of the investigation</li>
 * </ul>
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %clue_name%} - The name of the clue (for clue buttons)</li>
 *   <li>{@code %clue_type%} - The type of the clue</li>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 *   <li>{@code %clue_count%} - Total number of clues</li>
 * </ul>
 */
public class InvestigationClueListMenuConfig extends InvestigationMenuConfig {

    private final String clueItemButtonMiniMessage;

    private final int clueItemButtonWidth;

    private final String clueRevealItemMiniMessage;

    private final String clueRevealCorpseMiniMessage;

    private final String clueRevealUnknownMiniMessage;

    private final String clueTypeLabelMiniMessage;

    private final int clueTypeLabelWidth;

    private final String nextPageButtonMiniMessage;

    private final int nextPageButtonWidth;

    private final String previousPageButtonMiniMessage;

    private final int previousPageButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    private final String noCluesMiniMessage;

    public InvestigationClueListMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String clueItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int clueItemButtonWidth,
            @NotNull String clueRevealItemMiniMessage,
            @NotNull String clueRevealCorpseMiniMessage,
            @NotNull String clueRevealUnknownMiniMessage,
            @NotNull String clueTypeLabelMiniMessage,
            @Range(from = 1, to = 1024) int clueTypeLabelWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String noCluesMiniMessage,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationStatusMiniMessage,
                placeholders);
        this.clueItemButtonMiniMessage = clueItemButtonMiniMessage;
        this.clueItemButtonWidth = clueItemButtonWidth;
        this.clueRevealItemMiniMessage = clueRevealItemMiniMessage;
        this.clueRevealCorpseMiniMessage = clueRevealCorpseMiniMessage;
        this.clueRevealUnknownMiniMessage = clueRevealUnknownMiniMessage;
        this.clueTypeLabelMiniMessage = clueTypeLabelMiniMessage;
        this.clueTypeLabelWidth = clueTypeLabelWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.noCluesMiniMessage = noCluesMiniMessage;
    }

    public InvestigationClueListMenuConfig(@NotNull InvestigationClueListMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(
                settings.investigationTitleWidth(),
                settings.investigationMenuTitleMiniMessage(),
                settings.investigationNameMiniMessage(),
                settings.investigationStatusMiniMessage(),
                placeholders
        );
        this.clueItemButtonMiniMessage = settings.clueItemButtonMiniMessage();
        this.clueItemButtonWidth = settings.clueItemButtonWidth();
        this.clueRevealItemMiniMessage = settings.clueRevealItemMiniMessage();
        this.clueRevealCorpseMiniMessage = settings.clueRevealCorpseMiniMessage();
        this.clueRevealUnknownMiniMessage = settings.clueRevealUnknownMiniMessage();
        this.clueTypeLabelMiniMessage = settings.clueTypeLabelMiniMessage();
        this.clueTypeLabelWidth = settings.clueTypeLabelWidth();
        this.nextPageButtonMiniMessage = settings.nextPageButtonMiniMessage();
        this.nextPageButtonWidth = settings.nextPageButtonWidth();
        this.previousPageButtonMiniMessage = settings.previousPageButtonMiniMessage();
        this.previousPageButtonWidth = settings.previousPageButtonWidth();
        this.backButtonMiniMessage = settings.backButtonMiniMessage();
        this.backButtonWidth = settings.backButtonWidth();
        this.noCluesMiniMessage = settings.noCluesMiniMessage();
    }

    private static final String DEFAULT_ITEM_REVEAL = "<gray>Recovered from <white>%owner_name%";
    private static final String DEFAULT_CORPSE_REVEAL = "<gray>Identified as <white>%owner_name%";
    private static final String DEFAULT_UNKNOWN_REVEAL = "<dark_gray>Owner unknown";

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_ITEM_WIDTH = 250;

    /**
     * The label for one clue's row. The row's own values - its name and what it reveals - arrive
     * here rather than being baked into the menu's shared placeholders, the way the owner line on
     * the detail screens works.
     */
    public @NotNull Component getClueItemButton(@NotNull String revealTemplate, @NotNull Map<String, String> rowPlaceholders) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(rowPlaceholders);

        // The reveal is another configured template, so it is inlined before parsing and keeps its
        // colours. The name and the owner are runtime values and stay literal.
        String composed = MiniMessageUtil.composeTemplate(
                clueItemButtonMiniMessage, Map.of("%clue_reveal%", revealTemplate));

        return MiniMessageUtil.parseOrPlain(composed, merged);
    }

    /**
     * The reveal templates are handed back unparsed: the row substitutes one into
     * {@code %clue_reveal%} and parses the whole label once, so the reveal keeps its own colours.
     */
    public @NotNull String getItemRevealTemplate() {
        return orDefault(clueRevealItemMiniMessage, DEFAULT_ITEM_REVEAL);
    }

    public @NotNull String getCorpseRevealTemplate() {
        return orDefault(clueRevealCorpseMiniMessage, DEFAULT_CORPSE_REVEAL);
    }

    public @NotNull String getUnknownRevealTemplate() {
        return orDefault(clueRevealUnknownMiniMessage, DEFAULT_UNKNOWN_REVEAL);
    }

    private static @NotNull String orDefault(@Nullable String configured, @NotNull String fallback) {
        return configured == null || configured.isBlank() ? fallback : configured;
    }

    public @Range(from = 1, to = 1024) int getClueItemButtonWidth() {
        return clueItemButtonWidth > 0 ? clueItemButtonWidth : DEFAULT_ITEM_WIDTH;
    }

    public @NotNull Component getClueTypeLabel() {
        return MiniMessageUtil.parseOrPlain(clueTypeLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getClueTypeLabelWidth() {
        return clueTypeLabelWidth > 0 ? clueTypeLabelWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
        return nextPageButtonWidth > 0 ? nextPageButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
        return previousPageButtonWidth > 0 ? previousPageButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth > 0 ? backButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getNoCluesMessage() {
        return MiniMessageUtil.parseOrPlain(noCluesMiniMessage, placeholders);
    }

}

