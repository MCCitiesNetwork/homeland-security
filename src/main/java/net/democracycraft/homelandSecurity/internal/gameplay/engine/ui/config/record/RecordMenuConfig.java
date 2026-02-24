package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Base configuration for record menus.
 * Provides common fields for displaying player record information.
 * <p>
 * Common placeholders available to all record menus:
 * <ul>
 *   <li>{@code %player_name%} - The name of the player whose record is displayed</li>
 *   <li>{@code %created_at%} - The date/time when the record was created (formatted)</li>
 * </ul>
 */
public abstract class RecordMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %player_name%")
    protected final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "menu-title-width", comment = "Width of the menu title in pixels")
    protected final int menuTitleWidth;

    @ConfigValue(fieldName = "player-name-minimessage", comment = "Label showing the player name. Placeholders: %player_name%")
    protected final String playerNameMiniMessage;

    @ConfigValue(fieldName = "player-name-width", comment = "Width of the player name label in pixels")
    protected final int playerNameWidth;

    @ConfigValue(fieldName = "created-at-minimessage", comment = "Label showing record creation date. Placeholders: %created_at%")
    protected final String createdAtMiniMessage;

    @ConfigValue(fieldName = "created-at-width", comment = "Width of the created at label in pixels")
    protected final int createdAtWidth;

    @ConfigValue(fieldName = "close-button-minimessage", comment = "Text for the close button")
    protected final String closeButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-width", comment = "Width of the close button in pixels")
    protected final int closeButtonWidth;

    protected final Map<String, String> placeholders;

    protected RecordMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String playerNameMiniMessage,
            @Range(from = 1, to = 1024) int playerNameWidth,
            @NotNull String createdAtMiniMessage,
            @Range(from = 1, to = 1024) int createdAtWidth,
            @NotNull String closeButtonMiniMessage,
            @Range(from = 1, to = 1024) int closeButtonWidth,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.menuTitleWidth = menuTitleWidth;
        this.playerNameMiniMessage = playerNameMiniMessage;
        this.playerNameWidth = playerNameWidth;
        this.createdAtMiniMessage = createdAtMiniMessage;
        this.createdAtWidth = createdAtWidth;
        this.closeButtonMiniMessage = closeButtonMiniMessage;
        this.closeButtonWidth = closeButtonWidth;
        this.placeholders = placeholders;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getMenuTitleWidth() {
        return menuTitleWidth;
    }

    public @NotNull Component getPlayerName() {
        return MiniMessageUtil.parseOrPlain(playerNameMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPlayerNameWidth() {
        return playerNameWidth;
    }

    public @NotNull Component getCreatedAt() {
        return MiniMessageUtil.parseOrPlain(createdAtMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCreatedAtWidth() {
        return createdAtWidth;
    }

    public @NotNull Component getCloseButton() {
        return MiniMessageUtil.parseOrPlain(closeButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCloseButtonWidth() {
        return closeButtonWidth;
    }
}
