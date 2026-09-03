package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedJailListMenuConfig")
public class JailListMenuConfig implements DialogConfig {

    private static final int DEFAULT_PAGE_BUTTON_WIDTH = 120;
    private static final int DEFAULT_PAGE_INFO_WIDTH = 160;

    /** Falls back to the design default when the key is absent from an older config file. */
    private static @Range(from = 1, to = 1024) int clampWidth(int width, int fallback) {
        return width > 0 ? Math.min(width, 1024) : fallback;
    }

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "title of the jail list menu (MiniMessage format)")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "jail-item-button-minimessage", comment = "text for each jail item button in the menu (MiniMessage)")
    private final String jailItemButtonMiniMessage;

    @ConfigValue(fieldName = "jail-item-button-width")
    private final int jailItemButtonWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "text for the previous page button (MiniMessage)")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width", comment = "width of the previous page button in pixels")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "text for the next page button (MiniMessage)")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width", comment = "width of the next page button in pixels")
    private final int nextPageButtonWidth;

    @ConfigValue(fieldName = "page-info-minimessage")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "width of the page info text in pixels")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "no-jails-minimessage", comment = "message shown when there are no jails to display (MiniMessage)")
    private final String noJailsMiniMessage;


    @ConfigValue(fieldName = "close-button-minimessage", comment = "Button that closes this screen")
    private final String closeButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-width", comment = "The width of the close button")
    private final int closeButtonWidth;

    public JailListMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String jailItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int jailItemButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String pageInfoMiniMessage,
            @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String noJailsMiniMessage) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.jailItemButtonMiniMessage = jailItemButtonMiniMessage;
        this.jailItemButtonWidth = jailItemButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.noJailsMiniMessage = noJailsMiniMessage;
        this.closeButtonMiniMessage = "";
        this.closeButtonWidth = 0;
    }

    public JailListMenuConfig(
            @NotNull GeneratedJailListMenuConfig config) {
        this.closeButtonMiniMessage = config.getCloseButtonMiniMessage();
        this.closeButtonWidth = config.getCloseButtonWidth();
        this.menuTitleMiniMessage = config.getMenuTitleMiniMessage();
        this.jailItemButtonMiniMessage = config.getJailItemButtonMiniMessage();
        this.jailItemButtonWidth = config.getJailItemButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.previousPageButtonWidth = config.getPreviousPageButtonWidth();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.nextPageButtonWidth = config.getNextPageButtonWidth();
        this.pageInfoMiniMessage = config.getPageInfoMiniMessage();
        this.pageInfoWidth = config.getPageInfoWidth();
        this.noJailsMiniMessage = config.getNoJailsMiniMessage();
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage);
    }

    public @NotNull Component getJailItemButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(jailItemButtonMiniMessage, placeholders);
    }

    public int getJailItemButtonWidth() {
        return jailItemButtonWidth;
    }

    public @NotNull Component getPreviousPageButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @NotNull Component getNextPageButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @NotNull Component getPageInfo(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
        return clampWidth(previousPageButtonWidth, DEFAULT_PAGE_BUTTON_WIDTH);
    }

    public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
        return clampWidth(nextPageButtonWidth, DEFAULT_PAGE_BUTTON_WIDTH);
    }

    public @Range(from = 1, to = 1024) int getPageInfoWidth() {
        return clampWidth(pageInfoWidth, DEFAULT_PAGE_INFO_WIDTH);
    }

    public @NotNull Component getNoJails() {
        return MiniMessageUtil.parseOrPlain(noJailsMiniMessage);
    }

    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getJailItemButtonMiniMessage() { return jailItemButtonMiniMessage; }
    public @NotNull String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public @NotNull String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public @NotNull String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public @NotNull String getNoJailsMiniMessage() { return noJailsMiniMessage; }


    public @NotNull Component closeButtonText() {
        // No placeholders: a close label has nothing about the screen to say.
        return MiniMessageUtil.parseOrPlain(
                closeButtonMiniMessage == null || closeButtonMiniMessage.isBlank()
                        ? "<gray>Close" : closeButtonMiniMessage);
    }

    public int closeButtonWidth() {
        return closeButtonWidth > 0 ? closeButtonWidth : 116;
    }
}
