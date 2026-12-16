package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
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

    private static final @NotNull String LAST_DETECTIVE = "%last_detective%";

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
        return text(settings().infoLine(), Map.of("%progress%", String.valueOf(progress)),
                Map.of(LAST_DETECTIVE, last));
    }
}
