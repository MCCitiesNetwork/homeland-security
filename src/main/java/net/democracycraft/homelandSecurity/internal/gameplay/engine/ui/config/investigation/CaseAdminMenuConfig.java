package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for the Case Admin screen.
 * <p>
 * Screen-wide placeholders: {@code %case_reference%} and {@code %victim_name%}. A status is passed
 * as a component, since it carries its configured colour.
 */
public class CaseAdminMenuConfig extends ScreenText<CaseAdminMenuSettings> {

    private static final String STATUS = "%investigation_status%";

    public CaseAdminMenuConfig(@NotNull CaseAdminMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** @param status the case's status, in its configured colour */
    public @NotNull Component status(@NotNull ComponentLike status) {
        return text(settings().statusMiniMessage(), Map.of(), Map.of(STATUS, status));
    }

    /** @param status the new status, in its configured colour */
    public @NotNull Component statusSaved(@NotNull ComponentLike status) {
        return text(settings().statusSavedMiniMessage(), Map.of(), Map.of(STATUS, status));
    }
}
