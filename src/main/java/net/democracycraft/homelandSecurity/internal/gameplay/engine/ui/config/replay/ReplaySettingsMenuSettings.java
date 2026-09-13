package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.replay;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/replay/replay-settings-menu.yml}, as Configurate
 * reads them. {@link ReplaySettingsMenuConfig} is built from this and is what the plugin uses; what
 * each setting does is written above it in the file.
 */
@ConfigSerializable
public record ReplaySettingsMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("status-text-minimessage") String statusTextMiniMessage,
        @Setting("status-text-width") int statusTextWidth,
        @Setting("state-preparing-label") String statePreparingLabel,
        @Setting("state-playing-label") String statePlayingLabel,
        @Setting("state-paused-label") String statePausedLabel,
        @Setting("state-finished-label") String stateFinishedLabel,
        @Setting("direction-forward-label") String directionForwardLabel,
        @Setting("direction-reverse-label") String directionReverseLabel,
        @Setting("resume-button-minimessage") String resumeButtonMiniMessage,
        @Setting("resume-button-width") int resumeButtonWidth,
        @Setting("reverse-button-minimessage") String reverseButtonMiniMessage,
        @Setting("reverse-button-width") int reverseButtonWidth,
        @Setting("freecam-button-minimessage") String freecamButtonMiniMessage,
        @Setting("freecam-button-width") int freecamButtonWidth,
        @Setting("lockcam-button-minimessage") String lockcamButtonMiniMessage,
        @Setting("lockcam-button-width") int lockcamButtonWidth,
        @Setting("speed-input-label-minimessage") String speedInputLabelMiniMessage,
        @Setting("speed-input-width") int speedInputWidth,
        @Setting("speed-input-step") double speedInputStep,
        @Setting("apply-speed-button-minimessage") String applySpeedButtonMiniMessage,
        @Setting("apply-speed-button-width") int applySpeedButtonWidth,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("close-button-width") int closeButtonWidth
) {
}
