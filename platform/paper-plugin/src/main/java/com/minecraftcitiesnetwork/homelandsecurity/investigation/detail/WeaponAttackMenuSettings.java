package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;

/**
 * The settings in {@code game-config/menu-config/investigation/weapon-attack-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record WeaponAttackMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("attacker-info-minimessage") @Required @NotNull String attackerInfoMiniMessage,
        @Setting("victim-info-minimessage") @Required @NotNull String victimInfoMiniMessage,
        @Setting("damage-info-minimessage") @Required @NotNull String damageInfoMiniMessage,
        @Setting("time-info-minimessage") @Required @NotNull String timeInfoMiniMessage,
        @Setting("location-info-minimessage") @Required @NotNull String locationInfoMiniMessage,
        @Setting("shot-info-minimessage") @Required @NotNull String shotInfoMiniMessage,
        @Setting("hazard-info-minimessage") @Required @NotNull String hazardInfoMiniMessage,
        @Setting("compass-points") @Required @NotNull List<String> compassPoints,
        @Setting("weapon-label-minimessage") @Required @NotNull String weaponLabelMiniMessage,
        @Setting("weapon-item-height") int weaponItemHeight,
        @Setting("weapon-item-width") int weaponItemWidth,
        @Setting("no-weapon-minimessage") @Required @NotNull String noWeaponMiniMessage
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
