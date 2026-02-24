package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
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
@Configurable(name = "GeneratedAttackListMenuConfig")
public class AttackListMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The title of the attack list menu. Placeholders: %attack_count%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "menu-title-width", comment = "Width of menu title in pixels")
    private final int menuTitleWidth;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Label showing page info. Placeholders: %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "Width of page info label in pixels")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "attack-entry-minimessage", comment = "Format for each attack entry. Placeholders: %attack_time%, %attack_damage%, %attack_was_lethal%")
    private final String attackEntryMiniMessage;

    @ConfigValue(fieldName = "attack-entry-width", comment = "Width of attack entry in pixels")
    private final int attackEntryWidth;

    @ConfigValue(fieldName = "attack-item-height", comment = "Height of weapon item display in pixels")
    private final int attackItemHeight;

    @ConfigValue(fieldName = "attack-item-width", comment = "Width of weapon item display in pixels")
    private final int attackItemWidth;

    @ConfigValue(fieldName = "no-attacks-minimessage", comment = "Message when no attacks exist")
    private final String noAttacksMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width", comment = "Width of previous page button in pixels")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width", comment = "Width of next page button in pixels")
    private final int nextPageButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of back button in pixels")
    private final int backButtonWidth;

    @ConfigValue(fieldName = "items-per-page", comment = "Number of attacks to display per page")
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

    public AttackListMenuConfig(@NotNull GeneratedAttackListMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getMenuTitleWidth(),
                config.getPageInfoMiniMessage(),
                config.getPageInfoWidth(),
                config.getAttackEntryMiniMessage(),
                config.getAttackEntryWidth(),
                config.getAttackItemHeight(),
                config.getAttackItemWidth(),
                config.getNoAttacksMiniMessage(),
                config.getPreviousPageButtonMiniMessage(),
                config.getPreviousPageButtonWidth(),
                config.getNextPageButtonMiniMessage(),
                config.getNextPageButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                config.getItemsPerPage(),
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

    @Contract(" -> new")
    public static @NotNull AttackListMenuConfig createTestConfig() {
        return new AttackListMenuConfig(
                "<red>Attacks (%attack_count%)</red>",                   // menuTitleMiniMessage
                300,                                                     // menuTitleWidth
                "<gray>Page %current_page%/%total_pages%</gray>",       // pageInfoMiniMessage
                200,                                                     // pageInfoWidth
                "<white>%attack_time% - Damage: %attack_damage% %attack_was_lethal%</white>", // attackEntryMiniMessage
                400,                                                     // attackEntryWidth
                64,                                                      // attackItemHeight
                64,                                                      // attackItemWidth
                "<gray>No attacks recorded.</gray>",                    // noAttacksMiniMessage
                "<gray>← Previous</gray>",                              // previousPageButtonMiniMessage
                100,                                                     // previousPageButtonWidth
                "<gray>Next →</gray>",                                  // nextPageButtonMiniMessage
                100,                                                     // nextPageButtonWidth
                "<gray>← Back</gray>",                                  // backButtonMiniMessage
                100,                                                     // backButtonWidth
                5,                                                       // itemsPerPage
                Map.of()
        );
    }
}
