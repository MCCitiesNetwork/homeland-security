package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/surrender-confirm-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record SurrenderConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-line-minimessage") String infoLineMiniMessage,
        @Setting("charges-line-minimessage") String chargesLineMiniMessage,
        @Setting("sentence-line-minimessage") String sentenceLineMiniMessage,
        @Setting("comparison-line-minimessage") String comparisonLineMiniMessage,
        @Setting("destination-line-minimessage") String destinationLineMiniMessage,
        @Setting("confirm-button-label") String confirmButtonLabel,
        @Setting("cancel-button-label") String cancelButtonLabel,
        @Setting("left-room-text") String leftRoomText,
        @Setting("not-available-text") String notAvailableText,
        @Setting("surrender-failed-text") String surrenderFailedText,
        @Setting("no-jail-text") String noJailText,
        @Setting("surrendered-minimessage") String surrenderedMiniMessage
) implements ScreenSettings {
}
