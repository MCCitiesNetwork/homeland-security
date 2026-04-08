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

@Configurable(name = "GeneratedJailConfirmMenuConfig")
public class JailConfirmMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "MiniMessage for the menu title")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "send-to-jail-button-minimessage", comment = "MiniMessage for the send to jail button")
    private final String sendToJailButtonMiniMessage;

    @ConfigValue(fieldName = "send-to-jail-button-width", comment = "width of the send to jail button in pixels")
    private final int sendToJailButtonWidth;

    @ConfigValue(fieldName = "cancel-button-minimessage", comment = "MiniMessage for the cancel button. Placeholders: %player_name%, %jail_name%")
    private final String cancelButtonMiniMessage;

    @ConfigValue(fieldName = "cancel-button-width")
    private final int cancelButtonWidth;

    @ConfigValue(fieldName = "info-text-minimessage")
    private final String infoTextMiniMessage;

    @ConfigValue(fieldName = "info-text-width")
    private final int infoTextWidth;

    private final Map<String, String> placeholders;

    public JailConfirmMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String sendToJailButtonMiniMessage,
            @Range(from = 1, to = 1024) int sendToJailButtonWidth,
            @NotNull String cancelButtonMiniMessage,
            @Range(from = 1, to = 1024) int cancelButtonWidth,
            @NotNull String infoTextMiniMessage,
            @Range(from = 1, to = 1024) int infoTextWidth) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.sendToJailButtonMiniMessage = sendToJailButtonMiniMessage;
        this.sendToJailButtonWidth = sendToJailButtonWidth;
        this.cancelButtonMiniMessage = cancelButtonMiniMessage;
        this.cancelButtonWidth = cancelButtonWidth;
        this.infoTextMiniMessage = infoTextMiniMessage;
        this.infoTextWidth = infoTextWidth;
        this.placeholders = Map.of();
    }

    public JailConfirmMenuConfig(
            @NotNull GeneratedJailConfirmMenuConfig config,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = config.getMenuTitleMiniMessage();
        this.sendToJailButtonMiniMessage = config.getSendToJailButtonMiniMessage();
        this.sendToJailButtonWidth = config.getSendToJailButtonWidth();
        this.cancelButtonMiniMessage = config.getCancelButtonMiniMessage();
        this.cancelButtonWidth = config.getCancelButtonWidth();
        this.infoTextMiniMessage = config.getInfoTextMiniMessage();
        this.infoTextWidth = config.getInfoTextWidth();
        this.placeholders = placeholders;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getSendToJailButton() {
        return MiniMessageUtil.parseOrPlain(sendToJailButtonMiniMessage, placeholders);
    }

    public int getSendToJailButtonWidth() {
        return sendToJailButtonWidth;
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
    public @NotNull String getSendToJailButtonMiniMessage() { return sendToJailButtonMiniMessage; }
    public @NotNull String getCancelButtonMiniMessage() { return cancelButtonMiniMessage; }
    public @NotNull String getInfoTextMiniMessage() { return infoTextMiniMessage; }

}
