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

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "title of the processing room list menu (MiniMessage format)")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "room-item-button-minimessage", comment = "One row per processing room, nearest first; picking one starts the compass guide towards it (MiniMessage). Placeholders: %room_name%, %distance% (horizontal blocks from you to the room center, ? when unreachable)")
    private final String roomItemButtonMiniMessage;

    @ConfigValue(fieldName = "room-item-button-width")
    private final int roomItemButtonWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "text for the previous page button (MiniMessage)")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "text for the next page button (MiniMessage)")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "page-info-minimessage")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "no-rooms-minimessage", comment = "message shown when there are no processing rooms to display (MiniMessage)")
    private final String noRoomsMiniMessage;

    public ProcessingRoomListMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String roomItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int roomItemButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @NotNull String nextPageButtonMiniMessage,
            @NotNull String pageInfoMiniMessage,
            @NotNull String noRoomsMiniMessage) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.roomItemButtonMiniMessage = roomItemButtonMiniMessage;
        this.roomItemButtonWidth = roomItemButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.noRoomsMiniMessage = noRoomsMiniMessage;
    }

    public ProcessingRoomListMenuConfig(
            @NotNull GeneratedProcessingRoomListMenuConfig config) {
        this.menuTitleMiniMessage = config.getMenuTitleMiniMessage();
        this.roomItemButtonMiniMessage = config.getRoomItemButtonMiniMessage();
        this.roomItemButtonWidth = config.getRoomItemButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.pageInfoMiniMessage = config.getPageInfoMiniMessage();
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

    public @NotNull Component getNoRooms() {
        return MiniMessageUtil.parseOrPlain(noRoomsMiniMessage);
    }

    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getRoomItemButtonMiniMessage() { return roomItemButtonMiniMessage; }
    public @NotNull String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public @NotNull String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public @NotNull String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public @NotNull String getNoRoomsMiniMessage() { return noRoomsMiniMessage; }
}