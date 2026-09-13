package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public class ProcessingRoomListMenuConfig implements DialogConfig {

    private static final int DEFAULT_PAGE_BUTTON_WIDTH = 120;
    private static final int DEFAULT_PAGE_INFO_WIDTH = 160;

    /** Falls back to the design default when the key is absent from an older config file. */
    private static @Range(from = 1, to = 1024) int clampWidth(int width, int fallback) {
        return width > 0 ? Math.min(width, 1024) : fallback;
    }

    private final String menuTitleMiniMessage;

    private final String roomItemButtonMiniMessage;

    private final int roomItemButtonWidth;

    private final String previousPageButtonMiniMessage;

    private final int previousPageButtonWidth;

    private final String nextPageButtonMiniMessage;

    private final int nextPageButtonWidth;

    private final String pageInfoMiniMessage;

    private final int pageInfoWidth;

    private final String noRoomsMiniMessage;

    private final String closeButtonMiniMessage;

    private final int closeButtonWidth;

    public ProcessingRoomListMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String roomItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int roomItemButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String pageInfoMiniMessage,
            @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String noRoomsMiniMessage) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.roomItemButtonMiniMessage = roomItemButtonMiniMessage;
        this.roomItemButtonWidth = roomItemButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.noRoomsMiniMessage = noRoomsMiniMessage;
        this.closeButtonMiniMessage = "";
        this.closeButtonWidth = 0;
    }

    public ProcessingRoomListMenuConfig(
            @NotNull ProcessingRoomListMenuSettings settings) {
        this.closeButtonMiniMessage = settings.closeButtonMiniMessage();
        this.closeButtonWidth = settings.closeButtonWidth();
        this.menuTitleMiniMessage = settings.menuTitleMiniMessage();
        this.roomItemButtonMiniMessage = settings.roomItemButtonMiniMessage();
        this.roomItemButtonWidth = settings.roomItemButtonWidth();
        this.previousPageButtonMiniMessage = settings.previousPageButtonMiniMessage();
        this.previousPageButtonWidth = settings.previousPageButtonWidth();
        this.nextPageButtonMiniMessage = settings.nextPageButtonMiniMessage();
        this.nextPageButtonWidth = settings.nextPageButtonWidth();
        this.pageInfoMiniMessage = settings.pageInfoMiniMessage();
        this.pageInfoWidth = settings.pageInfoWidth();
        this.noRoomsMiniMessage = settings.noRoomsMiniMessage();
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage);
    }

    public @NotNull Component getRoomItemButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(roomItemButtonMiniMessage, placeholders);
    }

    public int getRoomItemButtonWidth() {
        return roomItemButtonWidth;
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

    public @NotNull Component getNoRooms() {
        return MiniMessageUtil.parseOrPlain(noRoomsMiniMessage);
    }

    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getRoomItemButtonMiniMessage() { return roomItemButtonMiniMessage; }
    public @NotNull String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public @NotNull String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public @NotNull String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public @NotNull String getNoRoomsMiniMessage() { return noRoomsMiniMessage; }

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
