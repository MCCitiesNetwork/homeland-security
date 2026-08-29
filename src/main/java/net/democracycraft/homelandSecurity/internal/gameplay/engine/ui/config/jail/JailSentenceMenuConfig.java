package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedJailSentenceMenuConfig")
public class JailSentenceMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the sentence dialog (MiniMessage). Placeholders: %player_name%, %remaining_time%, %total_time%, %jail_name%, %reason%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "status-serving-minimessage", comment = "Status line while the sentence clock is running (MiniMessage). Placeholders: %player_name%, %remaining_time%, %total_time%, %jail_name%, %reason%")
    private final String statusServingMiniMessage;

    @ConfigValue(fieldName = "status-paused-minimessage", comment = "Status line while the sentence is paused, e.g. target offline (MiniMessage). Placeholders: %player_name%, %remaining_time%, %total_time%, %jail_name%, %reason%")
    private final String statusPausedMiniMessage;

    @ConfigValue(fieldName = "status-fugitive-minimessage", comment = "Status line while the prisoner is a fugitive (MiniMessage). Placeholders: %player_name%, %remaining_time%, %total_time%, %jail_name%, %reason%")
    private final String statusFugitiveMiniMessage;

    @ConfigValue(fieldName = "remaining-line-minimessage", comment = "Remaining-time line (MiniMessage). Placeholders: %player_name%, %remaining_time%, %total_time%, %jail_name%, %reason%")
    private final String remainingLineMiniMessage;

    @ConfigValue(fieldName = "info-line-minimessage", comment = "Sentence facts line (MiniMessage). Placeholders: %player_name%, %remaining_time%, %total_time%, %jail_name%, %reason%")
    private final String infoLineMiniMessage;

    @ConfigValue(fieldName = "body-width", comment = "Width of the dialog body lines (1-1024)")
    private final int bodyWidth;

    @ConfigValue(fieldName = "close-button-minimessage", comment = "Close button text (MiniMessage, no placeholders)")
    private final String closeButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-width", comment = "Width of the close button (1-1024)")
    private final int closeButtonWidth;

    @ConfigValue(fieldName = "not-serving-minimessage", comment = "Chat message when the target has no active sentence (MiniMessage). Placeholders: %player_name%")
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
    public JailSentenceMenuConfig(@NotNull GeneratedJailSentenceMenuConfig generated, @NotNull Map<String, String> placeholders) {
        this(
                generated.getMenuTitleMiniMessage(),
                generated.getStatusServingMiniMessage(),
                generated.getStatusPausedMiniMessage(),
                generated.getStatusFugitiveMiniMessage(),
                generated.getRemainingLineMiniMessage(),
                generated.getInfoLineMiniMessage(),
                generated.getBodyWidth(),
                generated.getCloseButtonMiniMessage(),
                generated.getCloseButtonWidth(),
                generated.getNotServingMiniMessage(),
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
