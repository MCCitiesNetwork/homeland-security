package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the suspect detail menu: what this investigation has on one suspect, opened
 * from their row in the suspect list.
 * <p>
 * Available placeholders (pre-bound by the suspect list before the menu is built):
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %victim_name%} - The resolved name of the victim</li>
 *   <li>{@code %suspect_name%} - The resolved name of the suspect</li>
 *   <li>{@code %suspect_uuid%} - The suspect's unique identifier</li>
 *   <li>{@code %attack_count%} - How many of the fight's attacks are theirs</li>
 *   <li>{@code %total_damage%} - The damage they dealt across the fight</li>
 *   <li>{@code %lethal_blow%} - Whether they landed the killing blow</li>
 *   <li>{@code %weapon%} - What they were holding for their last recorded attack</li>
 *   <li>{@code %location_at_crime%} - Where they stood, formatted as world x, y, z</li>
 * </ul>
 */
public class SuspectDetailMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 300;

    private final String menuTitleMiniMessage;

    private final String suspectDetailMiniMessage;

    private final int suspectDetailWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    protected final @NotNull Map<String, String> placeholders;

    public SuspectDetailMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String suspectDetailMiniMessage,
            int suspectDetailWidth,
            @NotNull String backButtonMiniMessage,
            int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.suspectDetailMiniMessage = suspectDetailMiniMessage;
        this.suspectDetailWidth = suspectDetailWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = Map.copyOf(placeholders);
    }

    /**
     * Adapter constructor pre-binding one suspect's data for the whole screen.
     */
    public SuspectDetailMenuConfig(@NotNull SuspectDetailMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.suspectDetailMiniMessage(),
                settings.suspectDetailWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getSuspectDetail() {
        return MiniMessageUtil.parseOrPlain(suspectDetailMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSuspectDetailWidth() {
        return clampWidth(suspectDetailWidth);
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
