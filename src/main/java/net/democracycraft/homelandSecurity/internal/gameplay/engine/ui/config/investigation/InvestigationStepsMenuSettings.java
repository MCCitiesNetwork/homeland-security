package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-steps-menu.yml}, as
 * Configurate reads them. {@link InvestigationStepsMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationStepsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("step-entry-minimessage") String stepEntryMiniMessage,
        @Setting("status-completed-minimessage") String statusCompletedMiniMessage,
        @Setting("status-current-minimessage") String statusCurrentMiniMessage,
        @Setting("status-pending-minimessage") String statusPendingMiniMessage,
        @Setting("track-label") String trackLabel,
        @Setting("tracked-status-minimessage") String trackedStatusMiniMessage
) implements ScreenSettings {
}
