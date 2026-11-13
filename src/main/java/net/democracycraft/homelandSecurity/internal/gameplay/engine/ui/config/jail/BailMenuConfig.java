package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The bail screen's text, and the two chat replies the bail command gives before it opens.
 * <p>
 * Placeholders available to all templates:
 * <ul>
 *   <li>{@code %player_name%} - the prisoner the bail is for</li>
 *   <li>{@code %payer_name%} - whoever is paying</li>
 *   <li>{@code %remaining_time%} - sentence still to serve</li>
 *   <li>{@code %amount%} - the price, already rendered with the currency symbol</li>
 *   <li>{@code %symbol%} - the currency symbol on its own</li>
 *   <li>{@code %jail_name%} - the jail region holding the prisoner</li>
 *   <li>{@code %reason%} - the reason recorded when they were jailed</li>
 * </ul>
 * Chat templates left empty are skipped, the same convention the notification configs use.
 */
public class BailMenuConfig extends ScreenText<BailMenuSettings> {

    public BailMenuConfig(@NotNull BailMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** The chat reply when the target has no sentence to buy out, or null when it is blank. */
    public @Nullable Component notJailedMessage() {
        return textOrNull(settings().notJailedMiniMessage());
    }

    /** The chat reply when bail is switched off, or null when it is blank. */
    public @Nullable Component bailsDisabledMessage() {
        return textOrNull(settings().bailsDisabledMiniMessage());
    }

    private @Nullable Component textOrNull(@Nullable String template) {
        return template == null || template.isBlank() ? null : text(template);
    }
}
