package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedProcessingRoomListMenuConfig")
public class ProcessingRoomListMenuConfig implements DialogConfig {

    private static final int DEFAULT_PAGE_BUTTON_WIDTH = 120;
    private static final int DEFAULT_PAGE_INFO_WIDTH = 160;

    /** Falls back to the design default when the key is absent from an older config file. */
    private static @Range(from = 1, to = 1024) int clampWidth(int width, int fallback) {
        return width > 0 ? Math.min(width, 1024) : fallback;
    }

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "title of the processing room list menu (MiniMessage format)")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "room-item-button-minimessage", comment = "One row per processing room, nearest first; picking one starts the compass guide towards it (MiniMessage). Placeholders: %room_name%, %distance% (horizontal blocks from you to the room center, ? when unreachable)")
    private final String roomItemButtonMiniMessage;

    @ConfigValue(fieldName = "room-item-button-width")
    private final int roomItemButtonWidth;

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

    @ConfigValue(fieldName = "no-rooms-minimessage", comment = "message shown when there are no processing rooms to display (MiniMessage)")
    private final String noRoomsMiniMessage;

    @ConfigValue(fieldName = "close-button-minimessage", comment = "Button that closes this screen")
    private final String closeButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-width", comment = "The width of the close button")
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
            @NotNull GeneratedProcessingRoomListMenuConfig config) {
        this.closeButtonMiniMessage = config.getCloseButtonMiniMessage();
        this.closeButtonWidth = config.getCloseButtonWidth();
        this.menuTitleMiniMessage = config.getMenuTitleMiniMessage();
        this.roomItemButtonMiniMessage = config.getRoomItemButtonMiniMessage();
        this.roomItemButtonWidth = config.getRoomItemButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.previousPageButtonWidth = config.getPreviousPageButtonWidth();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.nextPageButtonWidth = config.getNextPageButtonWidth();
        this.pageInfoMiniMessage = config.getPageInfoMiniMessage();
        this.pageInfoWidth = config.getPageInfoWidth();
        this.noRoomsMiniMessage = config.getNoRoomsMiniMessage();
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
