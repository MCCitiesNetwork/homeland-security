package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-steps-menu.yml}, as
 * Configurate reads them. {@link InvestigationStepsMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationStepsMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("step-entry-minimessage") String stepEntryMiniMessage,
        @Setting("step-entry-width") int stepEntryWidth,
        @Setting("status-completed-minimessage") String statusCompletedMiniMessage,
        @Setting("status-current-minimessage") String statusCurrentMiniMessage,
        @Setting("status-pending-minimessage") String statusPendingMiniMessage,
        @Setting("track-button-minimessage") String trackButtonMiniMessage,
        @Setting("track-button-width") int trackButtonWidth,
        @Setting("track-confirmed-minimessage") String trackConfirmedMiniMessage,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
