package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/menu-config/investigation/weapon-attack-menu.yml}, as
 * Configurate reads them. {@link WeaponAttackMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WeaponAttackMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("menu-title-width") int menuTitleWidth,
        @Setting("attacker-info-minimessage") String attackerInfoMiniMessage,
        @Setting("attacker-info-width") int attackerInfoWidth,
        @Setting("victim-info-minimessage") String victimInfoMiniMessage,
        @Setting("victim-info-width") int victimInfoWidth,
        @Setting("damage-info-minimessage") String damageInfoMiniMessage,
        @Setting("damage-info-width") int damageInfoWidth,
        @Setting("time-info-minimessage") String timeInfoMiniMessage,
        @Setting("time-info-width") int timeInfoWidth,
        @Setting("location-info-minimessage") String locationInfoMiniMessage,
        @Setting("location-info-width") int locationInfoWidth,
        @Setting("shot-info-minimessage") String shotInfoMiniMessage,
        @Setting("shot-info-width") int shotInfoWidth,
        @Setting("hazard-info-minimessage") String hazardInfoMiniMessage,
        @Setting("hazard-info-width") int hazardInfoWidth,
        @Setting("compass-points") List<String> compassPoints,
        @Setting("weapon-label-minimessage") String weaponLabelMiniMessage,
        @Setting("weapon-label-width") int weaponLabelWidth,
        @Setting("weapon-item-height") int weaponItemHeight,
        @Setting("weapon-item-width") int weaponItemWidth,
        @Setting("no-weapon-minimessage") String noWeaponMiniMessage,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
