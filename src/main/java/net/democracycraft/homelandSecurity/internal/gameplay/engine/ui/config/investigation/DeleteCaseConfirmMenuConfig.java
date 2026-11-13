package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for the confirmation shown before a case is deleted from Case Admin.
 * <p>
 * Screen-wide placeholders: {@code %case_reference%} and {@code %victim_name%}. The records text
 * takes what the eraser's preview counted, and {@code %kept_jailings%}, the kept-jailing lines
 * already rendered.
 */
public class DeleteCaseConfirmMenuConfig extends ScreenText<DeleteCaseConfirmMenuSettings> {

    public DeleteCaseConfirmMenuConfig(@NotNull DeleteCaseConfirmMenuSettings settings,
                                       @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /**
     * @param status the case's status, in its configured colour
     */
    public @NotNull Component infoText(@NotNull ComponentLike status, int detectives, int clues) {
        return text(settings().infoTextMiniMessage(),
                Map.of("%detective_count%", String.valueOf(detectives), "%clue_count%", String.valueOf(clues)),
                Map.of("%investigation_status%", status));
    }

    /**
     * @param counts       {@code %charges%}, {@code %jailings%}, {@code %players%} and {@code %released%}
     * @param keptJailings the kept-jailing lines, rendered; empty when no jailing is kept
     */
    public @NotNull Component recordsText(@NotNull Map<String, String> counts, @NotNull ComponentLike keptJailings) {
        return text(settings().recordsTextMiniMessage(), counts, Map.of("%kept_jailings%", keptJailings));
    }
}
