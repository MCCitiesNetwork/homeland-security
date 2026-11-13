package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for a detective's steps through one case, one row per step.
 * <p>
 * Screen-wide placeholders are the case's own, such as {@code %case_reference%} and
 * {@code %investigation_title%}. Each row also binds {@code %step_number%}, {@code %total_steps%},
 * {@code %step_name%} and {@code %step_status%}, the status being one of the three labels.
 */
public class InvestigationStepsMenuConfig extends ScreenText<InvestigationStepsMenuSettings> {

    /** The three states a row can be in. */
    public enum StepRowStatus {
        COMPLETED,
        CURRENT,
        PENDING
    }

    public InvestigationStepsMenuConfig(@NotNull InvestigationStepsMenuSettings settings,
                                        @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** A row's status label as plain text, so it can ride in {@code %step_status%}. */
    public @NotNull String statusLabel(@NotNull StepRowStatus status) {
        String template = switch (status) {
            case COMPLETED -> settings().statusCompletedMiniMessage();
            case CURRENT -> settings().statusCurrentMiniMessage();
            case PENDING -> settings().statusPendingMiniMessage();
        };
        return PlainTextComponentSerializer.plainText().serialize(text(template));
    }
}
