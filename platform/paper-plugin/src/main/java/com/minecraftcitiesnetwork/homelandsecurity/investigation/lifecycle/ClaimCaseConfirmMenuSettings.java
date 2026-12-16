package com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/claim-case-confirm-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record ClaimCaseConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-text-minimessage") @Required @NotNull String infoTextMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("claimed-status-minimessage") @Required @NotNull String claimedStatusMiniMessage
) implements ScreenSettings {
}
