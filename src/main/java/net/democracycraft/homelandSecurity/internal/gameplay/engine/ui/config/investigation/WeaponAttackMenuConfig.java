package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.List;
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
public class WeaponAttackMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final int menuTitleWidth;

    private final String attackerInfoMiniMessage;

    private final int attackerInfoWidth;

    private final String victimInfoMiniMessage;

    private final int victimInfoWidth;

    private final String damageInfoMiniMessage;

    private final int damageInfoWidth;

    private final String timeInfoMiniMessage;

    private final int timeInfoWidth;

    private final String locationInfoMiniMessage;

    private final int locationInfoWidth;

    private final String shotInfoMiniMessage;

    private final int shotInfoWidth;

    private final List<String> compassPoints;

    private final String weaponLabelMiniMessage;

    private final int weaponLabelWidth;

    private final int weaponItemHeight;

    private final int weaponItemWidth;

    private final String noWeaponMiniMessage;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    /**
     * Set from the settings, like {@link #fragments}, rather than through the positional
     * constructor: that one already takes twenty-three arguments in runs of the same type.
     */
    private String hazardInfoMiniMessage = "";

    private int hazardInfoWidth = DEFAULT_HAZARD_INFO_WIDTH;

    private static final int DEFAULT_HAZARD_INFO_WIDTH = 250;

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
            @NotNull String shotInfoMiniMessage,
            @Range(from = 1, to = 1024) int shotInfoWidth,
            @Nullable List<String> compassPoints,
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
        this.shotInfoMiniMessage = shotInfoMiniMessage;
        this.shotInfoWidth = shotInfoWidth;
        this.compassPoints = compassPoints == null ? List.of() : List.copyOf(compassPoints);
        this.placeholders = placeholders;
        this.fragments = Map.of();
    }

    /**
     * Creates a new config instance with resolved placeholders.
     */
    public WeaponAttackMenuConfig(@NotNull WeaponAttackMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(settings, placeholders, Map.of());
    }

    /**
     * Creates a new config instance with resolved placeholders and the markup fragments to inline.
     */
    public WeaponAttackMenuConfig(
            @NotNull WeaponAttackMenuSettings settings,
            @NotNull Map<String, String> placeholders,
            @NotNull Map<String, String> fragments
    ) {
        this(
                settings.menuTitleMiniMessage(),
                settings.menuTitleWidth(),
                settings.attackerInfoMiniMessage(),
                settings.attackerInfoWidth(),
                settings.victimInfoMiniMessage(),
                settings.victimInfoWidth(),
                settings.damageInfoMiniMessage(),
                settings.damageInfoWidth(),
                settings.timeInfoMiniMessage(),
                settings.timeInfoWidth(),
                settings.locationInfoMiniMessage(),
                settings.locationInfoWidth(),
                settings.weaponLabelMiniMessage(),
                settings.weaponLabelWidth(),
                settings.weaponItemHeight(),
                settings.weaponItemWidth(),
                settings.noWeaponMiniMessage(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                settings.shotInfoMiniMessage() == null ? "" : settings.shotInfoMiniMessage(),
                settings.shotInfoWidth() > 0 ? settings.shotInfoWidth() : 250,
                settings.compassPoints(),
                placeholders
        );
        this.fragments = fragments;
        this.hazardInfoMiniMessage = settings.hazardInfoMiniMessage() == null ? "" : settings.hazardInfoMiniMessage();
        this.hazardInfoWidth = settings.hazardInfoWidth() > 0 ? settings.hazardInfoWidth() : DEFAULT_HAZARD_INFO_WIDTH;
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

    public @NotNull Component getHazardInfo() {
        return render(hazardInfoMiniMessage);
    }

    public @Range(from = 1, to = 1024) int getHazardInfoWidth() {
        return hazardInfoWidth;
    }

    public @NotNull Component getShotInfo() {
        return render(shotInfoMiniMessage);
    }

    public @NotNull String getShotInfoMiniMessage() {
        return shotInfoMiniMessage;
    }

    public @Range(from = 1, to = 1024) int getShotInfoWidth() {
        return shotInfoWidth;
    }

    public @NotNull List<String> getCompassPoints() {
        return compassPoints;
    }

}
