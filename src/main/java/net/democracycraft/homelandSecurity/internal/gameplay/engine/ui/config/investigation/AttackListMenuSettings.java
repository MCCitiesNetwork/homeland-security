package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/attack-list-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record AttackListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("attack-entry-minimessage") String attackEntryMiniMessage,
        @Setting("no-attacks-minimessage") String noAttacksMiniMessage
) implements ScreenSettings {
}
