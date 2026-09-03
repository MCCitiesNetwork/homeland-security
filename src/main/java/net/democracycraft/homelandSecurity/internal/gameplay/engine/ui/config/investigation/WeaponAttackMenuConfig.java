package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the attack detail menu.
 * Shows detailed information about a single attack including the weapon used.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %attack_id%} - Short identifier of the attack</li>
 *   <li>{@code %attacker_name%} - Name of the attacker</li>
 *   <li>{@code %attacker_uuid%} - UUID of the attacker</li>
 *   <li>{@code %victim_name%} - Name of the victim</li>
 *   <li>{@code %victim_uuid%} - UUID of the victim</li>
 *   <li>{@code %attack_time%} - When the attack occurred</li>
 *   <li>{@code %attack_damage%} - Damage dealt</li>
 *   <li>{@code %attack_was_hit%} - Whether the attack connected</li>
 *   <li>{@code %attack_was_lethal%} - Whether the attack was lethal</li>
 *   <li>{@code %attack_location%} - Location where attack occurred</li>
 *   <li>{@code %investigation_title%} - Title of the parent investigation</li>
 * </ul>
 */
@Configurable(name = "GeneratedWeaponAttackMenuConfig")
public class WeaponAttackMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The title of the attack detail menu. Placeholders: %attack_id%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "menu-title-width", comment = "Width of menu title in pixels")
    private final int menuTitleWidth;

    @ConfigValue(fieldName = "attacker-info-minimessage", comment = "Label showing attacker info. Placeholders: %attacker_name%, %attacker_uuid%")
    private final String attackerInfoMiniMessage;

    @ConfigValue(fieldName = "attacker-info-width", comment = "Width of attacker info label in pixels")
    private final int attackerInfoWidth;

    @ConfigValue(fieldName = "victim-info-minimessage", comment = "Label showing victim info. Placeholders: %victim_name%, %victim_uuid%")
    private final String victimInfoMiniMessage;

    @ConfigValue(fieldName = "victim-info-width", comment = "Width of victim info label in pixels")
    private final int victimInfoWidth;

    @ConfigValue(fieldName = "damage-info-minimessage", comment = "Label showing damage details. Placeholders: %attack_damage%, %attack_was_hit%, %attack_was_lethal%")
    private final String damageInfoMiniMessage;

    @ConfigValue(fieldName = "damage-info-width", comment = "Width of damage info label in pixels")
    private final int damageInfoWidth;

    @ConfigValue(fieldName = "time-info-minimessage", comment = "Label showing attack time. Placeholders: %attack_time%")
    private final String timeInfoMiniMessage;

    @ConfigValue(fieldName = "time-info-width", comment = "Width of time info label in pixels")
    private final int timeInfoWidth;

    @ConfigValue(fieldName = "location-info-minimessage", comment = "Label showing attack location. Placeholders: %attack_location%")
    private final String locationInfoMiniMessage;

    @ConfigValue(fieldName = "location-info-width", comment = "Width of location info label in pixels")
    private final int locationInfoWidth;

    @ConfigValue(fieldName = "weapon-label-minimessage", comment = "Label above the weapon display")
    private final String weaponLabelMiniMessage;

    @ConfigValue(fieldName = "weapon-label-width", comment = "Width of weapon label in pixels")
    private final int weaponLabelWidth;

    @ConfigValue(fieldName = "weapon-item-height", comment = "Height of weapon item display in pixels")
    private final int weaponItemHeight;

    @ConfigValue(fieldName = "weapon-item-width", comment = "Width of weapon item display in pixels")
    private final int weaponItemWidth;

    @ConfigValue(fieldName = "no-weapon-minimessage", comment = "Message when no weapon data is available")
    private final String noWeaponMiniMessage;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of back button in pixels")
    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    /**
     * Plugin-authored markup inlined into every template before it is parsed - the hit and
     * lethality badges, which carry their own colour. Kept apart from {@link #placeholders}, whose
     * values are bound as literal text and would otherwise render their tags.
     */
    protected Map<String, String> fragments;

    public WeaponAttackMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String attackerInfoMiniMessage,
            @Range(from = 1, to = 1024) int attackerInfoWidth,
            @NotNull String victimInfoMiniMessage,
            @Range(from = 1, to = 1024) int victimInfoWidth,
            @NotNull String damageInfoMiniMessage,
            @Range(from = 1, to = 1024) int damageInfoWidth,
            @NotNull String timeInfoMiniMessage,
            @Range(from = 1, to = 1024) int timeInfoWidth,
            @NotNull String locationInfoMiniMessage,
            @Range(from = 1, to = 1024) int locationInfoWidth,
            @NotNull String weaponLabelMiniMessage,
            @Range(from = 1, to = 1024) int weaponLabelWidth,
            @Range(from = 1, to = 1024) int weaponItemHeight,
            @Range(from = 1, to = 1024) int weaponItemWidth,
            @NotNull String noWeaponMiniMessage,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.menuTitleWidth = menuTitleWidth;
        this.attackerInfoMiniMessage = attackerInfoMiniMessage;
        this.attackerInfoWidth = attackerInfoWidth;
        this.victimInfoMiniMessage = victimInfoMiniMessage;
        this.victimInfoWidth = victimInfoWidth;
        this.damageInfoMiniMessage = damageInfoMiniMessage;
        this.damageInfoWidth = damageInfoWidth;
        this.timeInfoMiniMessage = timeInfoMiniMessage;
        this.timeInfoWidth = timeInfoWidth;
        this.locationInfoMiniMessage = locationInfoMiniMessage;
        this.locationInfoWidth = locationInfoWidth;
        this.weaponLabelMiniMessage = weaponLabelMiniMessage;
        this.weaponLabelWidth = weaponLabelWidth;
        this.weaponItemHeight = weaponItemHeight;
        this.weaponItemWidth = weaponItemWidth;
        this.noWeaponMiniMessage = noWeaponMiniMessage;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = placeholders;
        this.fragments = Map.of();
    }

    /**
     * Creates a new config instance with resolved placeholders.
     */
    public WeaponAttackMenuConfig(@NotNull GeneratedWeaponAttackMenuConfig generated, @NotNull Map<String, String> placeholders) {
        this(generated, placeholders, Map.of());
    }

    /**
     * Creates a new config instance with resolved placeholders and the markup fragments to inline.
     */
    public WeaponAttackMenuConfig(
            @NotNull GeneratedWeaponAttackMenuConfig generated,
            @NotNull Map<String, String> placeholders,
            @NotNull Map<String, String> fragments
    ) {
        this(
                generated.getMenuTitleMiniMessage(),
                generated.getMenuTitleWidth(),
                generated.getAttackerInfoMiniMessage(),
                generated.getAttackerInfoWidth(),
                generated.getVictimInfoMiniMessage(),
                generated.getVictimInfoWidth(),
                generated.getDamageInfoMiniMessage(),
                generated.getDamageInfoWidth(),
                generated.getTimeInfoMiniMessage(),
                generated.getTimeInfoWidth(),
                generated.getLocationInfoMiniMessage(),
                generated.getLocationInfoWidth(),
                generated.getWeaponLabelMiniMessage(),
                generated.getWeaponLabelWidth(),
                generated.getWeaponItemHeight(),
                generated.getWeaponItemWidth(),
                generated.getNoWeaponMiniMessage(),
                generated.getBackButtonMiniMessage(),
                generated.getBackButtonWidth(),
                placeholders
        );
        this.fragments = fragments;
    }

    /**
     * Inlines the plugin's own markup fragments, then binds the runtime values as literal text.
     */
    private @NotNull Component render(@Nullable String template) {
        return MiniMessageUtil.parseOrPlain(MiniMessageUtil.composeTemplate(template, fragments), placeholders);
    }

    @Override
    public @NotNull Component title() {
        return render(menuTitleMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getMenuTitleWidth() {
        return menuTitleWidth;
    }

    public @NotNull Component getAttackerInfo() {
        return render(attackerInfoMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getAttackerInfoWidth() {
        return attackerInfoWidth;
    }

    public @NotNull Component getVictimInfo() {
        return render(victimInfoMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getVictimInfoWidth() {
        return victimInfoWidth;
    }

    public @NotNull Component getDamageInfo() {
        return render(damageInfoMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getDamageInfoWidth() {
        return damageInfoWidth;
    }

    public @NotNull Component getTimeInfo() {
        return render(timeInfoMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getTimeInfoWidth() {
        return timeInfoWidth;
    }

    public @NotNull Component getLocationInfo() {
        return render(locationInfoMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getLocationInfoWidth() {
        return locationInfoWidth;
    }

    public @NotNull Component getWeaponLabel() {
        return render(weaponLabelMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getWeaponLabelWidth() {
        return weaponLabelWidth;
    }

    public @Range(from = 1, to = 1024) int getWeaponItemHeight() {
        return weaponItemHeight;
    }

    public @Range(from = 1, to = 1024) int getWeaponItemWidth() {
        return weaponItemWidth;
    }

    public @NotNull Component getNoWeaponMessage() {
        return render(noWeaponMiniMessage);
    }

    public @NotNull Component getBackButton() {
        return render(backButtonMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }

    public @NotNull String getMenuTitleMiniMessage() {
        return menuTitleMiniMessage;
    }

    public @NotNull String getAttackerInfoMiniMessage() {
        return attackerInfoMiniMessage;
    }

    public @NotNull String getVictimInfoMiniMessage() {
        return victimInfoMiniMessage;
    }

    public @NotNull String getDamageInfoMiniMessage() {
        return damageInfoMiniMessage;
    }

    public @NotNull String getTimeInfoMiniMessage() {
        return timeInfoMiniMessage;
    }

    public @NotNull String getLocationInfoMiniMessage() {
        return locationInfoMiniMessage;
    }

    public @NotNull String getWeaponLabelMiniMessage() {
        return weaponLabelMiniMessage;
    }

    public @NotNull String getNoWeaponMiniMessage() {
        return noWeaponMiniMessage;
    }

    public @NotNull String getBackButtonMiniMessage() {
        return backButtonMiniMessage;
    }

}
