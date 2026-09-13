package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Configuration for the jail sentence dialog: a read-only screen showing a prisoner's active
 * sentence (status, remaining time, where and why).
 * <p>
 * Placeholders across the templates: {@code %player_name%}, {@code %remaining_time%},
 * {@code %total_time%}, {@code %jail_name%}, {@code %reason%}.
 */
public class JailSentenceMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final String statusServingMiniMessage;

    private final String statusPausedMiniMessage;

    private final String statusFugitiveMiniMessage;

    private final String remainingLineMiniMessage;

    private final String infoLineMiniMessage;

    private final int bodyWidth;

    private final String closeButtonMiniMessage;

    private final int closeButtonWidth;

    private final String notServingMiniMessage;

    private final @NotNull Map<String, String> placeholders;

    public JailSentenceMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String statusServingMiniMessage,
            @NotNull String statusPausedMiniMessage,
            @NotNull String statusFugitiveMiniMessage,
            @NotNull String remainingLineMiniMessage,
            @NotNull String infoLineMiniMessage,
            int bodyWidth,
            @NotNull String closeButtonMiniMessage,
            int closeButtonWidth,
            @NotNull String notServingMiniMessage,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.statusServingMiniMessage = statusServingMiniMessage;
        this.statusPausedMiniMessage = statusPausedMiniMessage;
        this.statusFugitiveMiniMessage = statusFugitiveMiniMessage;
        this.remainingLineMiniMessage = remainingLineMiniMessage;
        this.infoLineMiniMessage = infoLineMiniMessage;
        this.bodyWidth = bodyWidth;
        this.closeButtonMiniMessage = closeButtonMiniMessage;
        this.closeButtonWidth = closeButtonWidth;
        this.notServingMiniMessage = notServingMiniMessage;
        this.placeholders = Map.copyOf(placeholders);
    }

    /**
     * Adapter constructor pre-binding the placeholders for one screen.
     */
    public JailSentenceMenuConfig(@NotNull JailSentenceMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.statusServingMiniMessage(),
                settings.statusPausedMiniMessage(),
                settings.statusFugitiveMiniMessage(),
                settings.remainingLineMiniMessage(),
                settings.infoLineMiniMessage(),
                settings.bodyWidth(),
                settings.closeButtonMiniMessage(),
                settings.closeButtonWidth(),
                settings.notServingMiniMessage(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getStatusServing() {
        return MiniMessageUtil.parseOrPlain(statusServingMiniMessage, placeholders);
    }

    public @NotNull Component getStatusPaused() {
        return MiniMessageUtil.parseOrPlain(statusPausedMiniMessage, placeholders);
    }

    public @NotNull Component getStatusFugitive() {
        return MiniMessageUtil.parseOrPlain(statusFugitiveMiniMessage, placeholders);
    }

    public @NotNull Component getRemainingLine() {
        return MiniMessageUtil.parseOrPlain(remainingLineMiniMessage, placeholders);
    }

    public @NotNull Component getInfoLine() {
        return MiniMessageUtil.parseOrPlain(infoLineMiniMessage, placeholders);
    }

    public int getBodyWidth() {
        return bodyWidth;
    }

    public @NotNull Component getCloseButton() {
        return MiniMessageUtil.parseOrPlain(closeButtonMiniMessage);
    }

    public int getCloseButtonWidth() {
        return closeButtonWidth;
    }

    public @NotNull Component getNotServing() {
        return MiniMessageUtil.parseOrPlain(notServingMiniMessage, placeholders);
    }
}
