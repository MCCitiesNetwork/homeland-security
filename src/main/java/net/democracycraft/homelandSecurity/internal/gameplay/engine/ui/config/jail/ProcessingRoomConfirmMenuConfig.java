package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public class ProcessingRoomConfirmMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final String confirmButtonMiniMessage;

    private final int confirmButtonWidth;

    private final String cancelButtonMiniMessage;

    private final int cancelButtonWidth;

    private final String infoTextMiniMessage;

    private final int infoTextWidth;

    private final Map<String, String> placeholders;

    public ProcessingRoomConfirmMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String confirmButtonMiniMessage,
            @Range(from = 1, to = 1024) int confirmButtonWidth,
            @NotNull String cancelButtonMiniMessage,
            @Range(from = 1, to = 1024) int cancelButtonWidth,
            @NotNull String infoTextMiniMessage,
            @Range(from = 1, to = 1024) int infoTextWidth
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.confirmButtonMiniMessage = confirmButtonMiniMessage;
        this.confirmButtonWidth = confirmButtonWidth;
        this.cancelButtonMiniMessage = cancelButtonMiniMessage;
        this.cancelButtonWidth = cancelButtonWidth;
        this.infoTextMiniMessage = infoTextMiniMessage;
        this.infoTextWidth = infoTextWidth;
        this.placeholders = Map.of();
    }

    public ProcessingRoomConfirmMenuConfig(
            @NotNull ProcessingRoomConfirmMenuSettings settings,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = settings.menuTitleMiniMessage();
        this.confirmButtonMiniMessage = settings.confirmButtonMiniMessage();
        this.confirmButtonWidth = settings.confirmButtonWidth();
        this.cancelButtonMiniMessage = settings.cancelButtonMiniMessage();
        this.cancelButtonWidth = settings.cancelButtonWidth();
        this.infoTextMiniMessage = settings.infoTextMiniMessage();
        this.infoTextWidth = settings.infoTextWidth();
        this.placeholders = placeholders;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getConfirmButton() {
        return MiniMessageUtil.parseOrPlain(confirmButtonMiniMessage, placeholders);
    }

    public int getConfirmButtonWidth() {
        return confirmButtonWidth;
    }

    public @NotNull Component getCancelButton() {
        return MiniMessageUtil.parseOrPlain(cancelButtonMiniMessage, placeholders);
    }

    public int getCancelButtonWidth() {
        return cancelButtonWidth;
    }

    public @NotNull Component getInfoText() {
        return MiniMessageUtil.parseOrPlain(infoTextMiniMessage, placeholders);
    }

    public int getInfoTextWidth() {
        return infoTextWidth;
    }

    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getConfirmButtonMiniMessage() { return confirmButtonMiniMessage; }
    public @NotNull String getCancelButtonMiniMessage() { return cancelButtonMiniMessage; }
    public @NotNull String getInfoTextMiniMessage() { return infoTextMiniMessage; }
}