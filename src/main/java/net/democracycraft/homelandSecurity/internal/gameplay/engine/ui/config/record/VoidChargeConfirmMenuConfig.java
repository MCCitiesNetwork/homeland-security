package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for the confirmation shown before one wanted charge is voided.
 * <p>
 * Screen-wide placeholders: everything the wanted entry screen describes a charge with, among them
 * {@code %player_name%}, {@code %reason%}, {@code %points%}, {@code %sentence%}, {@code %fine%},
 * {@code %filed%} and {@code %case_reference%}. The question also takes {@code %effect%}, the effect
 * lines already rendered. Each effect line and the status line bind their own extra values.
 */
public class VoidChargeConfirmMenuConfig extends ScreenText<VoidChargeConfirmMenuSettings> {

    private static final String EFFECT = "%effect%";

    public VoidChargeConfirmMenuConfig(@NotNull VoidChargeConfirmMenuSettings settings,
                                       @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /**
     * The question, with the effect lines in place of {@code %effect%}.
     *
     * @param effect the effect lines, already rendered
     */
    public @NotNull Component info(@NotNull Component effect) {
        return text(settings().infoTextMiniMessage(), Map.of(), Map.of(EFFECT, effect));
    }

    /**
     * The status line at the top of the screen the officer lands on after a void.
     *
     * @param wantedLevel their wanted level now
     * @param jailings    jailings erased
     * @param released    players released
     */
    public @NotNull Component voidedStatus(@NotNull String wantedLevel, @NotNull String jailings,
                                           @NotNull String released) {
        return text(settings().voidedStatus(),
                Map.of("%wanted_level%", wantedLevel, "%jailings%", jailings, "%released%", released));
    }
}
