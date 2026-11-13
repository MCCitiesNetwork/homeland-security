package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ReasonSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-create-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedCreateMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("reason-label-minimessage") String reasonLabelMiniMessage,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("reason-input-lines") int reasonInputLines,
        @Setting("reason-input-height") int reasonInputHeight,
        @Setting("victim-label-minimessage") String victimLabelMiniMessage,
        @Setting("victim-input-max-length") int victimInputMaxLength,
        @Setting("jail-time-label") String jailTimeLabel,
        @Setting("jail-time-initial") String jailTimeInitial,
        @Setting("fine-label") String fineLabel,
        @Setting("fine-initial") String fineInitial,
        @Setting("file-label") String fileLabel,
        @Setting("filed-status") String filedStatus,
        @Setting("missing-reason-status") String missingReasonStatus,
        @Setting("missing-victim-status") String missingVictimStatus,
        @Setting("jail-time-refused-status") String jailTimeRefusedStatus,
        @Setting("fine-refused-status") String fineRefusedStatus,
        @Setting("unknown-victim-status") String unknownVictimStatus,
        @Setting("record-load-failed-status") String recordLoadFailedStatus
) implements ScreenSettings {

    /** What the client allows a multi-line text box: at most this many lines, at most this tall. */
    public static final int MOST_REASON_LINES = 100;
    public static final int TALLEST_REASON_HEIGHT = 512;

    /** A UUID is this long, and the victim box accepts one. */
    public static final int UUID_LENGTH = 36;

    /** Long enough for any jail time or fine an officer would type. */
    public static final int AMOUNT_MAX_LENGTH = 16;

    public WantedCreateMenuSettings {
        reasonInputMaxLength = ReasonSettings.maxLength(reasonInputMaxLength);
        reasonInputLines = Math.clamp(reasonInputLines, 1, MOST_REASON_LINES);
        reasonInputHeight = Math.clamp(reasonInputHeight, 1, TALLEST_REASON_HEIGHT);
        // Never shorter than a UUID: the box accepts one, and a cut UUID names nobody.
        victimInputMaxLength = Math.max(UUID_LENGTH, victimInputMaxLength);
        jailTimeInitial = MiniMessageUtil.valueOr(jailTimeInitial, "");
        fineInitial = MiniMessageUtil.valueOr(fineInitial, "");
    }
}
