package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/delete-charge-confirm-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record DeleteChargeConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("deletion-line") @Required @NotNull String deletionLine,
        @Setting("fines-minimessage") @Required @NotNull String finesMiniMessage,
        @Setting("kept-jailing-line") @Required @NotNull String keptJailingLine,
        @Setting("no-review-minimessage") @Required @NotNull String noReviewMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("deleted-result") @Required @NotNull String deletedResult,
        @Setting("kept-jailing-result") @Required @NotNull String keptJailingResult,
        @Setting("reason-not-found-status") @Required @NotNull String reasonNotFoundStatus,
        @Setting("not-on-record-status") @Required @NotNull String notOnRecordStatus
) implements ScreenSettings {
}
