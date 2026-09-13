package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the attack list menu.
 * Shows a paginated list of attacks from a fight.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %fight_id%} - The unique identifier of the fight</li>
 *   <li>{@code %attack_count%} - Total number of attacks</li>
 *   <li>{@code %current_page%} - Current page number (1-indexed)</li>
 *   <li>{@code %total_pages%} - Total number of pages</li>
 *   <li>{@code %investigation_title%} - The title of the parent investigation</li>
 * </ul>
 * <p>
 * Attack item placeholders:
 * <ul>
 *   <li>{@code %attack_id%} - The unique identifier of the attack</li>
 *   <li>{@code %attack_time%} - When the attack occurred</li>
 *   <li>{@code %attack_damage%} - Damage dealt</li>
 *   <li>{@code %attack_was_hit%} - Whether the attack hit (true/false)</li>
 *   <li>{@code %attack_was_lethal%} - Whether the attack was lethal (true/false)</li>
 *   <li>{@code %victim_id%} - The victim UUID</li>
 * </ul>
 */
public class AttackListMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final int menuTitleWidth;

    private final String pageInfoMiniMessage;

    private final int pageInfoWidth;

    private final String attackEntryMiniMessage;

    private final int attackEntryWidth;

    private final int attackItemHeight;

    private final int attackItemWidth;

    private final String noAttacksMiniMessage;

    private final String previousPageButtonMiniMessage;

    private final int previousPageButtonWidth;

    private final String nextPageButtonMiniMessage;

    private final int nextPageButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    private final int itemsPerPage;

    protected final Map<String, String> placeholders;

    public AttackListMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String pageInfoMiniMessage,
            @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String attackEntryMiniMessage,
            @Range(from = 1, to = 1024) int attackEntryWidth,
            @Range(from = 1, to = 1024) int attackItemHeight,
            @Range(from = 1, to = 1024) int attackItemWidth,
            @NotNull String noAttacksMiniMessage,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @Range(from = 1, to = 100) int itemsPerPage,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.menuTitleWidth = menuTitleWidth;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.attackEntryMiniMessage = attackEntryMiniMessage;
        this.attackEntryWidth = attackEntryWidth;
        this.attackItemHeight = attackItemHeight;
        this.attackItemWidth = attackItemWidth;
        this.noAttacksMiniMessage = noAttacksMiniMessage;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.itemsPerPage = itemsPerPage;
        this.placeholders = placeholders;
    }

    public AttackListMenuConfig(@NotNull AttackListMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.menuTitleWidth(),
                settings.pageInfoMiniMessage(),
                settings.pageInfoWidth(),
                settings.attackEntryMiniMessage(),
                settings.attackEntryWidth(),
                settings.attackItemHeight(),
                settings.attackItemWidth(),
                settings.noAttacksMiniMessage(),
                settings.previousPageButtonMiniMessage(),
                settings.previousPageButtonWidth(),
                settings.nextPageButtonMiniMessage(),
                settings.nextPageButtonWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                settings.itemsPerPage(),
                placeholders
        );
    }

    private static final int DEFAULT_BUTTON_WIDTH = 100;
    private static final int DEFAULT_LABEL_WIDTH = 300;
    private static final int DEFAULT_ITEM_SIZE = 64;

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getMenuTitleWidth() {
        return menuTitleWidth > 0 ? menuTitleWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getPageInfo() {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPageInfoWidth() {
        return pageInfoWidth > 0 ? pageInfoWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull String getAttackEntryMiniMessage() {
        return attackEntryMiniMessage;
    }

    public @Range(from = 1, to = 1024) int getAttackEntryWidth() {
        return attackEntryWidth > 0 ? attackEntryWidth : DEFAULT_LABEL_WIDTH;
    }

    public @Range(from = 1, to = 1024) int getAttackItemHeight() {
        return attackItemHeight > 0 ? attackItemHeight : DEFAULT_ITEM_SIZE;
    }

    public @Range(from = 1, to = 1024) int getAttackItemWidth() {
        return attackItemWidth > 0 ? attackItemWidth : DEFAULT_ITEM_SIZE;
    }

    public @NotNull Component getNoAttacksMessage() {
        return MiniMessageUtil.parseOrPlain(noAttacksMiniMessage, placeholders);
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
        return previousPageButtonWidth > 0 ? previousPageButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
        return nextPageButtonWidth > 0 ? nextPageButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth > 0 ? backButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    private static final int DEFAULT_ITEMS_PER_PAGE = 5;

    public @Range(from = 1, to = 100) int getItemsPerPage() {
        return itemsPerPage > 0 ? itemsPerPage : DEFAULT_ITEMS_PER_PAGE;
    }

    // Getters for raw MiniMessage strings (needed by generated config)
    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public @NotNull String getNoAttacksMiniMessage() { return noAttacksMiniMessage; }
    public @NotNull String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public @NotNull String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public @NotNull String getBackButtonMiniMessage() { return backButtonMiniMessage; }

    public @NotNull Map<String, String> getPlaceholders() {
        return placeholders;
    }

}
