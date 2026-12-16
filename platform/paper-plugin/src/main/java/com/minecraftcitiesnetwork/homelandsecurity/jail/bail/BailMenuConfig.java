package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

/**
 * The bail screen's text, and the two chat replies the bail command gives before it opens.
 * <p>
 * Placeholders available to all templates:
 * <ul>
 *   <li>{@code %player_name%} - the prisoner the bail is for</li>
 *   <li>{@code %payer_name%} - whoever is paying</li>
 *   <li>{@code %remaining_time%} - sentence still to serve</li>
 *   <li>{@code %amount%} - the price, written the way the server's economy writes money</li>
 *   <li>{@code %jail_name%} - the jail region holding the prisoner</li>
 *   <li>{@code %reason%} - the reason recorded when they were jailed</li>
 * </ul>
 * Chat templates left empty are skipped, the same convention the notification configs use.
 */
public class BailMenuConfig extends ScreenText<BailMenuSettings> {

    public BailMenuConfig(@NotNull BailMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** The chat reply when the target has no sentence to buy out; empty when it is blank. */
    public @NotNull Optional<Component> notJailedMessage() {
        return Optional.of(settings().notJailedMiniMessage())
                .filter(template -> !template.isBlank())
                .map(template -> text(template));
    }

    /** The chat reply when bail is switched off; empty when it is blank. */
    public @NotNull Optional<Component> bailsDisabledMessage() {
        return Optional.of(settings().bailsDisabledMiniMessage())
                .filter(template -> !template.isBlank())
                .map(template -> text(template));
    }
}
