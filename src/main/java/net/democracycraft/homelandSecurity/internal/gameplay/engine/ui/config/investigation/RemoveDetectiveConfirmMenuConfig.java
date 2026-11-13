package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for the confirmation shown before a detective is taken off a case.
 * <p>
 * Screen-wide placeholders: {@code %case_reference%}, {@code %victim_name%} and
 * {@code %detective_name%}.
 */
public class RemoveDetectiveConfirmMenuConfig extends ScreenText<RemoveDetectiveConfirmMenuSettings> {

    private static final String LAST_DETECTIVE = "%last_detective%";

    public RemoveDetectiveConfirmMenuConfig(@NotNull RemoveDetectiveConfirmMenuSettings settings,
                                            @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /**
     * @param progress      the detective's progress points on the case
     * @param lastDetective whether removing them leaves an open case with nobody on it
     */
    public @NotNull Component infoText(int progress, boolean lastDetective) {
        Component last = lastDetective ? text(settings().lastDetectiveTextMiniMessage()) : Component.empty();
        return text(settings().infoTextMiniMessage(), Map.of("%progress%", String.valueOf(progress)),
                Map.of(LAST_DETECTIVE, last));
    }
}
