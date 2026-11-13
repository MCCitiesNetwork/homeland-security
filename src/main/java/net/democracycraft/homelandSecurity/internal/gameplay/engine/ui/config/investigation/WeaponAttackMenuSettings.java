package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;

/**
 * The settings in {@code game-config/menu-config/investigation/weapon-attack-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record WeaponAttackMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("attacker-info-minimessage") String attackerInfoMiniMessage,
        @Setting("victim-info-minimessage") String victimInfoMiniMessage,
        @Setting("damage-info-minimessage") String damageInfoMiniMessage,
        @Setting("time-info-minimessage") String timeInfoMiniMessage,
        @Setting("location-info-minimessage") String locationInfoMiniMessage,
        @Setting("shot-info-minimessage") String shotInfoMiniMessage,
        @Setting("hazard-info-minimessage") String hazardInfoMiniMessage,
        @Setting("compass-points") List<String> compassPoints,
        @Setting("weapon-label-minimessage") String weaponLabelMiniMessage,
        @Setting("weapon-item-height") int weaponItemHeight,
        @Setting("weapon-item-width") int weaponItemWidth,
        @Setting("no-weapon-minimessage") String noWeaponMiniMessage
) implements ScreenSettings {

    private static final int DEFAULT_ITEM_SIZE = 20;

    public WeaponAttackMenuSettings {
        weaponItemHeight = itemSize(weaponItemHeight);
        weaponItemWidth = itemSize(weaponItemWidth);
    }

    private static int itemSize(int configured) {
        return configured >= 1 && configured <= 256 ? configured : DEFAULT_ITEM_SIZE;
    }
}
