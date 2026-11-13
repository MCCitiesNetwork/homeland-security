package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-history-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record JailHistoryMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("no-jail-history-message-minimessage") String noJailHistoryMessageMiniMessage,
        @Setting("jail-event-minimessage") String jailEventMiniMessage,
        @Setting("missing-value-text") String missingValueText,
        @Setting("finished-text") String finishedText
) implements ScreenSettings {

    public JailHistoryMenuSettings {
        missingValueText = MiniMessageUtil.valueOr(missingValueText, "");
        finishedText = MiniMessageUtil.valueOr(finishedText, "");
    }
}
