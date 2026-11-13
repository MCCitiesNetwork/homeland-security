package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import org.jetbrains.annotations.NotNull;

/**
 * What a confirmation that asks why reads from its settings, beside its title: the reason box, the
 * line saying a reason is needed, and the confirm button.
 */
public interface ReasonSettings extends ScreenSettings {

    /** The longest reason that can be typed when the file gives none. */
    int DEFAULT_REASON_MAX_LENGTH = 128;

    /** The configured longest reason, or {@link #DEFAULT_REASON_MAX_LENGTH} when it is not positive. */
    static int maxLength(int configured) {
        return configured > 0 ? configured : DEFAULT_REASON_MAX_LENGTH;
    }

    /** The reason box's label (MiniMessage). */
    @NotNull String reasonInputLabelMiniMessage();

    /** The longest reason that can be typed. */
    int reasonInputMaxLength();

    /** The line shown when the reason was left empty (MiniMessage). */
    @NotNull String missingReasonMiniMessage();

    /** The confirm button's label. */
    @NotNull String confirmLabel();
}
