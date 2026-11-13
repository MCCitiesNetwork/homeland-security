package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminInvestigationSearch;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearchResolution;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The text of the case search form and its results, which share one file. The option labels are
 * styled, so the results' summary binds them as components, which {@link ScreenText} cannot.
 * <p>
 * Screen-wide placeholders: {@code %player_name%} (the player searched for, on the results).
 */
public class AdminSearchMenuConfig extends ScreenText<AdminSearchMenuSettings> {

    public AdminSearchMenuConfig(@NotNull AdminSearchMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** The search type's option label. */
    public @NotNull Component typeLabel(@NotNull AdminInvestigationSearch type) {
        return text(switch (type) {
            case SUSPECT -> settings().typeSuspectLabelMiniMessage();
            case VICTIM -> settings().typeVictimLabelMiniMessage();
            case DETECTIVE -> settings().typeDetectiveLabelMiniMessage();
        });
    }

    /** The resolution's option label. */
    public @NotNull Component resolutionLabel(@NotNull AdminSearchResolution resolution) {
        return text(switch (resolution) {
            case DEFAULT -> settings().resolutionDefaultLabelMiniMessage();
            case SELF_DEFENCE -> settings().resolutionSelfDefenceLabelMiniMessage();
        });
    }

    /** The line above the results, naming the type and resolution searched and how many cases matched. */
    public @NotNull Component resultsSummary(@NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution, int matches) {
        return text(settings().resultsSummaryMiniMessage(), Map.of("%matches%", String.valueOf(matches)),
                Map.of("%type%", typeLabel(type), "%resolution%", resolutionLabel(resolution)));
    }
}
