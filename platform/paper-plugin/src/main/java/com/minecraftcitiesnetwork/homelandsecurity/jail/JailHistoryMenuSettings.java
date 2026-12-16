package com.minecraftcitiesnetwork.homelandsecurity.jail;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-history-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record JailHistoryMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("no-jail-history-message-minimessage") @Required @NotNull String noJailHistoryMessageMiniMessage,
        @Setting("jail-event-minimessage") @Required @NotNull String jailEventMiniMessage,
        @Setting("missing-value-text") @Required @NotNull String missingValueText,
        @Setting("finished-text") @Required @NotNull String finishedText
) implements ScreenSettings {

    public JailHistoryMenuSettings {
        missingValueText = MiniMessageUtil.valueOr(missingValueText, "");
        finishedText = MiniMessageUtil.valueOr(finishedText, "");
    }
}
