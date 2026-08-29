package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedProcessingRoomConfirmMenuConfig")
public class ProcessingRoomConfirmMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "MiniMessage for the menu title")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "confirm-button-minimessage", comment = "Confirms starting the compass guide towards the chosen room - nobody is teleported, suspects are walked there (MiniMessage)")
    private final String confirmButtonMiniMessage;

    @ConfigValue(fieldName = "confirm-button-width", comment = "width of the confirm button in pixels")
    private final int confirmButtonWidth;

    @ConfigValue(fieldName = "cancel-button-minimessage", comment = "MiniMessage for the cancel button. Placeholders: %player_name%, %room_name%")
    private final String cancelButtonMiniMessage;

    @ConfigValue(fieldName = "cancel-button-width")
    private final int cancelButtonWidth;

    @ConfigValue(fieldName = "info-text-minimessage")
    private final String infoTextMiniMessage;

    @ConfigValue(fieldName = "info-text-width")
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
            @NotNull GeneratedProcessingRoomConfirmMenuConfig config,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = config.getMenuTitleMiniMessage();
        this.confirmButtonMiniMessage = config.getConfirmButtonMiniMessage();
        this.confirmButtonWidth = config.getConfirmButtonWidth();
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