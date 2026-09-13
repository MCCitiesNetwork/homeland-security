package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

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
public class ClaimCaseConfirmMenuConfig implements DialogConfig {

    private static final int DEFAULT_BUTTON_WIDTH = 180;
    private static final int DEFAULT_INFO_WIDTH = 400;

    private final String menuTitleMiniMessage;

    private final String infoTextMiniMessage;

    private final int infoTextWidth;

    private final String confirmButtonMiniMessage;

    private final int confirmButtonWidth;

    private final String cancelButtonMiniMessage;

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
            @NotNull ClaimCaseConfirmMenuSettings settings,
            @NotNull Map<String, String> placeholders
    ) {
        this(
                settings.menuTitleMiniMessage(),
                settings.infoTextMiniMessage(),
                settings.infoTextWidth(),
                settings.confirmButtonMiniMessage(),
                settings.confirmButtonWidth(),
                settings.cancelButtonMiniMessage(),
                settings.cancelButtonWidth(),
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
