package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/audit-entry-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AuditEntryMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject-line") @Required @NotNull String titleSubject,
        @Setting("jail-title-subject") @Required @NotNull String jailTitleSubject,
        @Setting("mode-investigation-label") @Required @NotNull String modeInvestigationLabel,
        @Setting("mode-attack-label") @Required @NotNull String modeAttackLabel,
        @Setting("mode-custom-label") @Required @NotNull String modeCustomLabel,
        @Setting("investigation-row-minimessage") @Required @NotNull String investigationRowMiniMessage,
        @Setting("attack-row-minimessage") @Required @NotNull String attackRowMiniMessage,
        @Setting("custom-row-minimessage") @Required @NotNull String customRowMiniMessage,
        @Setting("no-reason-text") @Required @NotNull String noReasonText,
        @Setting("no-results-minimessage") @Required @NotNull String noResultsMiniMessage,
        @Setting("empty-notice-minimessage") @Required @NotNull String emptyNoticeMiniMessage
) implements ScreenSettings {
}
