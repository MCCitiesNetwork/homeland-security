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

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "title of the jail list menu (MiniMessage format)")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "jail-item-button-minimessage", comment = "text for each jail item button in the menu (MiniMessage)")
    private final String jailItemButtonMiniMessage;

    @ConfigValue(fieldName = "jail-item-button-width")
    private final int jailItemButtonWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "text for the previous page button (MiniMessage)")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "text for the next page button (MiniMessage)")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "page-info-minimessage")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "no-jails-minimessage", comment = "message shown when there are no jails to display (MiniMessage)")
    private final String noJailsMiniMessage;

    private final Map<String, String> placeholders;

    public JailListMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String jailItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int jailItemButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @NotNull String nextPageButtonMiniMessage,
            @NotNull String pageInfoMiniMessage,
            @NotNull String noJailsMiniMessage) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.jailItemButtonMiniMessage = jailItemButtonMiniMessage;
        this.jailItemButtonWidth = jailItemButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.noJailsMiniMessage = noJailsMiniMessage;
        this.placeholders = Map.of();
    }

    public JailListMenuConfig(
            @NotNull GeneratedJailListMenuConfig config,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = config.getMenuTitleMiniMessage();
        this.jailItemButtonMiniMessage = config.getJailItemButtonMiniMessage();
        this.jailItemButtonWidth = config.getJailItemButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.pageInfoMiniMessage = config.getPageInfoMiniMessage();
        this.noJailsMiniMessage = config.getNoJailsMiniMessage();
        this.placeholders = placeholders;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getJailItemButton() {
        return MiniMessageUtil.parseOrPlain(jailItemButtonMiniMessage, placeholders);
    }

    public int getJailItemButtonWidth() {
        return jailItemButtonWidth;
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @NotNull Component getPageInfo() {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @NotNull Component getNoJails() {
        return MiniMessageUtil.parseOrPlain(noJailsMiniMessage, placeholders);
    }

    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getJailItemButtonMiniMessage() { return jailItemButtonMiniMessage; }
    public @NotNull String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public @NotNull String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public @NotNull String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public @NotNull String getNoJailsMiniMessage() { return noJailsMiniMessage; }

}
