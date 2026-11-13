package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for the confirmation shown before a whole case is voided.
 * <p>
 * Screen-wide placeholders: {@code %case_reference%} and {@code %victim_name%}. The question also
 * takes what the void takes off - {@code %charges%}, {@code %players%}, {@code %jailings%},
 * {@code %released%}, {@code %fines%} - and {@code %kept_jailings%}, the kept-jailing lines already
 * rendered.
 */
public class VoidCaseConfirmMenuConfig extends ScreenText<VoidCaseConfirmMenuSettings> {

    private static final String KEPT_JAILINGS = "%kept_jailings%";

    public VoidCaseConfirmMenuConfig(@NotNull VoidCaseConfirmMenuSettings settings,
                                     @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /**
     * What the void takes off.
     *
     * @param effect       the counts and amounts, keyed with their percent signs
     * @param keptJailings the kept-jailing lines, rendered; empty when no jailing is kept
     */
    public @NotNull Component info(@NotNull Map<String, String> effect, @NotNull ComponentLike keptJailings) {
        return text(settings().infoTextMiniMessage(), effect, Map.of(KEPT_JAILINGS, keptJailings));
    }
}
