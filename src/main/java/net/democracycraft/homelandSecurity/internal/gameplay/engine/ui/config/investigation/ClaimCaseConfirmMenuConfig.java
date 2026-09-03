package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Confirmation shown before a detective claims a case.
 * <p>
 * Placeholders: {@code %investigation_title%}, {@code %investigation_id%}, {@code %victim_name%},
 * {@code %clue_count%}, {@code %suspect_count%}.
 */
@Configurable(name = "GeneratedClaimCaseConfirmMenuConfig")
public class ClaimCaseConfirmMenuConfig implements DialogConfig {

    private static final int DEFAULT_BUTTON_WIDTH = 180;
    private static final int DEFAULT_INFO_WIDTH = 400;

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the claim-case confirmation")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "info-text-minimessage", comment = "What claiming the case means. Placeholders: %investigation_title%, %investigation_id%, %victim_name%, %clue_count%, %suspect_count%")
    private final String infoTextMiniMessage;

    @ConfigValue(fieldName = "info-text-width", comment = "Width of the info line in pixels")
    private final int infoTextWidth;

    @ConfigValue(fieldName = "confirm-button-minimessage", comment = "Button that claims the case")
    private final String confirmButtonMiniMessage;

    @ConfigValue(fieldName = "confirm-button-width", comment = "Width of the confirm button in pixels")
    private final int confirmButtonWidth;

    @ConfigValue(fieldName = "cancel-button-minimessage", comment = "Button that walks away without claiming it")
    private final String cancelButtonMiniMessage;

    @ConfigValue(fieldName = "cancel-button-width", comment = "Width of the cancel button in pixels")
    private final int cancelButtonWidth;

    private final Map<String, String> placeholders;

    public ClaimCaseConfirmMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String infoTextMiniMessage,
            @Range(from = 1, to = 1024) int infoTextWidth,
            @NotNull String confirmButtonMiniMessage,
            @Range(from = 1, to = 1024) int confirmButtonWidth,
            @NotNull String cancelButtonMiniMessage,
            @Range(from = 1, to = 1024) int cancelButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.infoTextMiniMessage = infoTextMiniMessage;
        this.infoTextWidth = infoTextWidth;
        this.confirmButtonMiniMessage = confirmButtonMiniMessage;
        this.confirmButtonWidth = confirmButtonWidth;
        this.cancelButtonMiniMessage = cancelButtonMiniMessage;
        this.cancelButtonWidth = cancelButtonWidth;
        this.placeholders = placeholders;
    }

    public ClaimCaseConfirmMenuConfig(
            @NotNull GeneratedClaimCaseConfirmMenuConfig config,
            @NotNull Map<String, String> placeholders
    ) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getInfoTextMiniMessage(),
                config.getInfoTextWidth(),
                config.getConfirmButtonMiniMessage(),
                config.getConfirmButtonWidth(),
                config.getCancelButtonMiniMessage(),
                config.getCancelButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getInfoText() {
        return MiniMessageUtil.parseOrPlain(infoTextMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInfoTextWidth() {
        return clampWidth(infoTextWidth, DEFAULT_INFO_WIDTH);
    }

    public @NotNull Component getConfirmButton() {
        return MiniMessageUtil.parseOrPlain(confirmButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getConfirmButtonWidth() {
        return clampWidth(confirmButtonWidth, DEFAULT_BUTTON_WIDTH);
    }

    public @NotNull Component getCancelButton() {
        return MiniMessageUtil.parseOrPlain(cancelButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCancelButtonWidth() {
        return clampWidth(cancelButtonWidth, DEFAULT_BUTTON_WIDTH);
    }

    private static @Range(from = 1, to = 1024) int clampWidth(int width, int fallback) {
        return width > 0 ? Math.min(width, 1024) : fallback;
    }
}
