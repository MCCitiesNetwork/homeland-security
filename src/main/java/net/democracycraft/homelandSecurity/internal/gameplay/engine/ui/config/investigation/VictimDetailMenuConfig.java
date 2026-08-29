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
 * Configuration for the victim detail menu: everything known about the victim of a murder
 * investigation, opened from the victim button of the murder investigation menu.
 * <p>
 * Available placeholders (pre-bound by the murder investigation menu):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %victim_name%} - The resolved name of the victim</li>
 *   <li>{@code %death_cause%} - The recorded cause of death</li>
 *   <li>{@code %crime_location%} - The crime scene coordinates, formatted as world x, y, z</li>
 *   <li>{@code %self_defence%} - Whether the killing was flagged as self defence</li>
 *   <li>{@code %clue_count%} - Number of clues in the investigation</li>
 *   <li>{@code %suspect_count%} - Number of suspects in the investigation</li>
 * </ul>
 */
@Configurable(name = "GeneratedVictimDetailMenuConfig")
public class VictimDetailMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %investigation_title%, %victim_name%, %death_cause%, %crime_location%, %self_defence%, %clue_count%, %suspect_count%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "victim-detail-minimessage", comment = "Body showing the full victim data. Placeholders: %investigation_title%, %victim_name%, %death_cause%, %crime_location%, %self_defence%, %clue_count%, %suspect_count%")
    private final String victimDetailMiniMessage;

    @ConfigValue(fieldName = "victim-detail-width", comment = "Width of the detail body in pixels")
    private final int victimDetailWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to the murder investigation menu). Placeholders: %investigation_title%, %victim_name%, %death_cause%, %crime_location%, %self_defence%, %clue_count%, %suspect_count%")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    public VictimDetailMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String victimDetailMiniMessage, @Range(from = 1, to = 1024) int victimDetailWidth,
            @NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.victimDetailMiniMessage = victimDetailMiniMessage;
        this.victimDetailWidth = victimDetailWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = placeholders;
    }

    public VictimDetailMenuConfig(@NotNull GeneratedVictimDetailMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getVictimDetailMiniMessage(),
                config.getVictimDetailWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getVictimDetail() {
        return MiniMessageUtil.parseOrPlain(victimDetailMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getVictimDetailWidth() {
        return victimDetailWidth;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }
}
