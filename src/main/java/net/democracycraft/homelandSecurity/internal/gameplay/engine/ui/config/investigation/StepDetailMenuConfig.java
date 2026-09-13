package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the step detail screen - the frame only.
 * <p>
 * The screen is modular: its info body comes from the steps configuration
 * ({@code <step-key>-menu-info-minimessage}), rendered with the step's own data, so what this file
 * configures is just the shell around it: title, widths, back button. Placeholders here are the
 * step's full set ({@code %step_name%}, {@code %step_number%}, {@code %total_steps%},
 * {@code %investigation_title%}, plus whatever the step type adds).
 */
public class StepDetailMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 300;

    private final String menuTitleMiniMessage;

    private final int descriptionWidth;

    private final int infoWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    private final @NotNull Map<String, String> placeholders;

    public StepDetailMenuConfig(
            @NotNull String menuTitleMiniMessage,
            int descriptionWidth,
            int infoWidth,
            @NotNull String backButtonMiniMessage,
            int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.descriptionWidth = descriptionWidth;
        this.infoWidth = infoWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = Map.copyOf(placeholders);
    }

    public StepDetailMenuConfig(@NotNull StepDetailMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.descriptionWidth(),
                settings.infoWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getDescriptionWidth() {
        return clampWidth(descriptionWidth);
    }

    public @Range(from = 1, to = 1024) int getInfoWidth() {
        return clampWidth(infoWidth);
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return clampWidth(backButtonWidth);
    }

    private static @Range(from = 1, to = 1024) int clampWidth(int width) {
        return width >= 1 && width <= 1024 ? width : DEFAULT_WIDTH;
    }
}
