package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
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
@Configurable(name = "GeneratedInvestigationClueListMenuConfig")
public class InvestigationClueListMenuConfig extends InvestigationMenuConfig {

    @ConfigValue(fieldName = "clue-item-button-minimessage", comment = "Text for clue item buttons. Placeholders: %clue_name%, %clue_reveal%")
    private final String clueItemButtonMiniMessage;

    @ConfigValue(fieldName = "clue-item-button-width", comment = "Width of clue item buttons in pixels")
    private final int clueItemButtonWidth;

    @ConfigValue(fieldName = "clue-reveal-item-minimessage", comment = "What an item clue reveals, shown on its row. Placeholders: %owner_name%")
    private final String clueRevealItemMiniMessage;

    @ConfigValue(fieldName = "clue-reveal-corpse-minimessage", comment = "What a corpse reveals, shown on its row. Placeholders: %owner_name%")
    private final String clueRevealCorpseMiniMessage;

    @ConfigValue(fieldName = "clue-reveal-unknown-minimessage", comment = "Shown on the row of a clue that belongs to nobody")
    private final String clueRevealUnknownMiniMessage;

    @ConfigValue(fieldName = "clue-type-label-minimessage", comment = "Label showing clue type. Placeholders: %clue_type%")
    private final String clueTypeLabelMiniMessage;

    @ConfigValue(fieldName = "clue-type-label-width", comment = "Width of clue type label in pixels")
    private final int clueTypeLabelWidth;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width", comment = "Width of next page button in pixels")
    private final int nextPageButtonWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width", comment = "Width of previous page button in pixels")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to investigation detail)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of back button in pixels")
    private final int backButtonWidth;

    @ConfigValue(fieldName = "no-clues-minimessage", comment = "Message shown when there are no clues")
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

    public InvestigationClueListMenuConfig(@NotNull GeneratedInvestigationClueListMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                placeholders
        );
        this.clueItemButtonMiniMessage = config.getClueItemButtonMiniMessage();
        this.clueItemButtonWidth = config.getClueItemButtonWidth();
        this.clueRevealItemMiniMessage = config.getClueRevealItemMiniMessage();
        this.clueRevealCorpseMiniMessage = config.getClueRevealCorpseMiniMessage();
        this.clueRevealUnknownMiniMessage = config.getClueRevealUnknownMiniMessage();
        this.clueTypeLabelMiniMessage = config.getClueTypeLabelMiniMessage();
        this.clueTypeLabelWidth = config.getClueTypeLabelWidth();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.nextPageButtonWidth = config.getNextPageButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.previousPageButtonWidth = config.getPreviousPageButtonWidth();
        this.backButtonMiniMessage = config.getBackButtonMiniMessage();
        this.backButtonWidth = config.getBackButtonWidth();
        this.noCluesMiniMessage = config.getNoCluesMiniMessage();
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

