package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ReasonSettings;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-create-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedCreateMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-text-minimessage") @Required @NotNull String infoTextMiniMessage,
        @Setting("reason-label-minimessage") @Required @NotNull String reasonLabelMiniMessage,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("reason-input-lines") int reasonInputLines,
        @Setting("reason-input-height") int reasonInputHeight,
        @Setting("victim-label-minimessage") @Required @NotNull String victimLabelMiniMessage,
        @Setting("victim-input-max-length") int victimInputMaxLength,
        @Setting("jail-time-label") @Required @NotNull String jailTimeLabel,
        @Setting("jail-time-capped-label") @Required @NotNull String jailTimeCappedLabel,
        @Setting("jail-time-initial") @Required @NotNull String jailTimeInitial,
        @Setting("fine-label") @Required @NotNull String fineLabel,
        @Setting("fine-initial") @Required @NotNull String fineInitial,
        @Setting("file-label") @Required @NotNull String fileLabel,
        @Setting("filed-status") @Required @NotNull String filedStatus,
        @Setting("filed-fines-off-result") @Required @NotNull String filedFinesOffResult,
        @Setting("missing-reason-status") @Required @NotNull String missingReasonStatus,
        @Setting("missing-victim-status") @Required @NotNull String missingVictimStatus,
        @Setting("jail-time-refused-result") @Required @NotNull String jailTimeRefusedResult,
        @Setting("fine-refused-status") @Required @NotNull String fineRefusedStatus,
        @Setting("unknown-victim-status") @Required @NotNull String unknownVictimStatus,
        @Setting("record-load-failed-status") @Required @NotNull String recordLoadFailedStatus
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
