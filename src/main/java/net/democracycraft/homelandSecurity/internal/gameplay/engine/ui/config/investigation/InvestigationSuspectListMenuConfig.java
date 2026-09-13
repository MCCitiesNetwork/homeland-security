package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the investigation suspects list menu.
 * Shows all perpetrators/suspects associated with an investigation.
 * <p>
 * Available placeholders (inherited from InvestigationMenuConfig):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %investigation_status%} - The current status of the investigation</li>
 * </ul>
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %suspect_name%} - The name of the suspect (for suspect buttons)</li>
 *   <li>{@code %suspect_role%} - The role of the suspect in the investigation</li>
 *   <li>{@code %current_page%} - The current page number (1-based)</li>
 *   <li>{@code %total_pages%} - The total number of pages</li>
 *   <li>{@code %suspect_count%} - Total number of suspects</li>
 * </ul>
 */
public class InvestigationSuspectListMenuConfig extends InvestigationMenuConfig {

    private final String suspectItemButtonMiniMessage;

    private final int suspectItemButtonWidth;

    private final String suspectRoleLabelMiniMessage;

    private final int suspectRoleLabelWidth;

    private final String nextPageButtonMiniMessage;

    private final int nextPageButtonWidth;

    private final String previousPageButtonMiniMessage;

    private final int previousPageButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    private final String noSuspectsMiniMessage;

    private final int suspectHeadDisplayWidth;

    private final int suspectHeadDisplayHeight;

    public InvestigationSuspectListMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String suspectItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int suspectItemButtonWidth,
            @NotNull String suspectRoleLabelMiniMessage,
            @Range(from = 1, to = 1024) int suspectRoleLabelWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String noSuspectsMiniMessage,
            @Range(from = 1, to = 256) int suspectHeadDisplayWidth,
            @Range(from = 1, to = 256) int suspectHeadDisplayHeight,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationStatusMiniMessage,
                placeholders);
        this.suspectItemButtonMiniMessage = suspectItemButtonMiniMessage;
        this.suspectItemButtonWidth = suspectItemButtonWidth;
        this.suspectRoleLabelMiniMessage = suspectRoleLabelMiniMessage;
        this.suspectRoleLabelWidth = suspectRoleLabelWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.noSuspectsMiniMessage = noSuspectsMiniMessage;
        this.suspectHeadDisplayWidth = suspectHeadDisplayWidth;
        this.suspectHeadDisplayHeight = suspectHeadDisplayHeight;
    }

    public InvestigationSuspectListMenuConfig(@NotNull InvestigationSuspectListMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(
                settings.investigationTitleWidth(),
                settings.investigationMenuTitleMiniMessage(),
                settings.investigationNameMiniMessage(),
                settings.investigationStatusMiniMessage(),
                placeholders
        );
        this.suspectItemButtonMiniMessage = settings.suspectItemButtonMiniMessage();
        this.suspectItemButtonWidth = settings.suspectItemButtonWidth();
        this.suspectRoleLabelMiniMessage = settings.suspectRoleLabelMiniMessage();
        this.suspectRoleLabelWidth = settings.suspectRoleLabelWidth();
        this.nextPageButtonMiniMessage = settings.nextPageButtonMiniMessage();
        this.nextPageButtonWidth = settings.nextPageButtonWidth();
        this.previousPageButtonMiniMessage = settings.previousPageButtonMiniMessage();
        this.previousPageButtonWidth = settings.previousPageButtonWidth();
        this.backButtonMiniMessage = settings.backButtonMiniMessage();
        this.backButtonWidth = settings.backButtonWidth();
        this.noSuspectsMiniMessage = settings.noSuspectsMiniMessage();
        this.suspectHeadDisplayWidth = settings.suspectHeadDisplayWidth();
        this.suspectHeadDisplayHeight = settings.suspectHeadDisplayHeight();
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_ITEM_WIDTH = 250;
    private static final int DEFAULT_HEAD_SIZE = 64;

    public @NotNull Component getSuspectItemButton() {
        return MiniMessageUtil.parseOrPlain(suspectItemButtonMiniMessage, placeholders);
    }

    /**
     * Renders one suspect row, merging the menu-level placeholders with the per-suspect ones
     * ({@code %suspect_name%}).
     */
    public @NotNull Component getSuspectItemButton(@NotNull Map<String, String> suspectPlaceholders) {
        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(suspectPlaceholders);
        return MiniMessageUtil.parseOrPlain(suspectItemButtonMiniMessage, merged);
    }

    public @Range(from = 1, to = 1024) int getSuspectItemButtonWidth() {
        return suspectItemButtonWidth > 0 ? suspectItemButtonWidth : DEFAULT_ITEM_WIDTH;
    }

    public @NotNull Component getSuspectRoleLabel() {
        return MiniMessageUtil.parseOrPlain(suspectRoleLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSuspectRoleLabelWidth() {
        return suspectRoleLabelWidth > 0 ? suspectRoleLabelWidth : DEFAULT_BUTTON_WIDTH;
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

    public @NotNull Component getNoSuspectsMessage() {
        return MiniMessageUtil.parseOrPlain(noSuspectsMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 256) int getSuspectHeadDisplayWidth() {
        return suspectHeadDisplayWidth > 0 ? suspectHeadDisplayWidth : DEFAULT_HEAD_SIZE;
    }

    public @Range(from = 1, to = 256) int getSuspectHeadDisplayHeight() {
        return suspectHeadDisplayHeight > 0 ? suspectHeadDisplayHeight : DEFAULT_HEAD_SIZE;
    }

}

