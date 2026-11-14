package net.democracycraft.homelandSecurity.fixtures;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyleSettings;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;

/**
 * The dialog style as {@code game-config/menu-config/dialog-style.yml} ships it.
 * {@code DialogStyleTest} checks that the shipped file reads into exactly these settings.
 */
public final class DialogStyles {

    private static final ComponentLogger LOGGER = ComponentLogger.logger("DialogStyles");

    private DialogStyles() {
    }

    /** The settings the shipped file holds. */
    public static @NotNull DialogStyleSettings shipped() {
        return new DialogStyleSettings(300, 300, 7,
                "Close", "Cancel", "« Back to ", "« Previous", "Next »", "Show",
                "<gray>Page <white>%current_page%<gray> of <white>%total_pages%",
                "Go to page <gray>(1-%total_pages%)",
                "Go to page: type a number from 1 to %total_pages%.",
                "Loading", "<gray>Loading...",
                "That screen could not be loaded. Try again in a moment.",
                "That did not go through. Try again in a moment.",
                "That is still loading. Try again in a moment.",
                "That case is no longer on the server.",
                "#00AAFF", "#FFFFFF", "#2EE6A6", "#FFE44D", "#FF2E2E",
                "#FF4D4D", "#FFFFFF", "#FFB000", "#9AA4BA", "#EEF1F8", "#FFD98C", "#44E06A", "#FF4D4D");
    }

    /** The style built from the shipped settings. */
    public static @NotNull DialogStyle style() {
        return new DialogStyle(shipped(), LOGGER);
    }
}
