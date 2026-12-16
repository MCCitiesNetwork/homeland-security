package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameLookups;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ShotDirections;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.WeaponLabels;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * The one way an attack opens its detail screen, so the attack log and the audit menu show the
 * same {@link WeaponAttackMenu} rather than each building their own. Pushes onto the
 * {@link MenuNavigator} trail, so the detail's Back returns to whichever list opened it.
 */
public final class AttackDetailMenus {

    private static final @NotNull SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("HH:mm:ss");

    private AttackDetailMenus() {
    }

    /**
     * Whether this attack has a detail menu - only attacks with a known attacker and something
     * they did it with do: a weapon attack, or a hazard somebody was put in the way of.
     */
    public static boolean hasDetail(@NotNull AttackDto attack) {
        return attack instanceof WeaponAttackDto || attack instanceof HazardAttackDto;
    }

    /**
     * Opens the attack's detail, resolving the attacker's name first. A no-op for an attack with
     * no detail menu (anonymous or non-weapon), so callers can pass any attack.
     */
    public static void open(@NotNull InvestigationHost plugin, @NotNull Player viewer, @NotNull AttackDto attack) {
        if (!hasDetail(attack) || !(attack instanceof AttackerAttackDto weaponAttack)) {
            return;
        }

        List<String> compassPoints = Objects.requireNonNullElse(
                plugin.investigationMenuConfigProvider().weaponAttackMenuConfig().compassPoints(), ShotDirections.DEFAULT_POINTS);
        UUID attackerId = weaponAttack.attackerUniqueIdentifier();
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP,
                NameLookups.players(plugin::homelandDatabase, plugin::profileService, List.of(attackerId)), names -> {
                    String attackerName = PlayerNames.displayName(attackerId, names);
                    Map<String, String> values = attackPlaceholders(attack, compassPoints,
                            id -> id.equals(attackerId) ? attackerName : PlayerNames.displayName(id));
                    values.put("%attacker_name%", attackerName);
                    return Opening.screen(new WeaponAttackMenu(plugin, weaponAttack, values, attackBadges(attack), viewer));
                });
    }

    /**
     * The per-attack values a detail screen binds. Both name whoever the hit landed on, which for
     * the deceased's own swings is not the deceased.
     */
    public static @NotNull Map<String, String> attackPlaceholders(@NotNull AttackDto attack) {
        return attackPlaceholders(attack, ShotDirections.DEFAULT_POINTS, PlayerNames::displayName);
    }

    /**
     * The same, with the compass labels the server configured for {@code %shot_direction%}, and
     * each player's name from {@code names}, asked once per player.
     * A weapon attack also binds {@code %weapon_name%}; a projectile attack binds
     * {@code %shot_distance%} in blocks and {@code %shot_direction%} as a compass point; a hazard
     * attack binds {@code %hazard%}, and {@code %weapon_name%} as what put them in its way.
     */
    private static @NotNull Map<String, String> attackPlaceholders(@NotNull AttackDto attack,
                                                                   @NotNull List<String> compassPoints,
                                                                   @NotNull Function<UUID, String> names) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%attack_id%", CaseReference.of(attack.uniqueIdentifier()));
        placeholders.put("%attack_time%", DATE_FORMAT.format(new Date(attack.timestamp().toEpochMilliUtc())));
        placeholders.put("%attack_damage%", String.format("%.1f", attack.damage()));
        String victimName = names.apply(attack.victimUniqueIdentifier());
        placeholders.put("%victim_id%", victimName);
        placeholders.put("%victim_name%", victimName);
        placeholders.put("%attack_location%", String.format("X: %.1f, Y: %.1f, Z: %.1f",
                attack.location().x(),
                attack.location().y(),
                attack.location().z()));
        if (attack instanceof AttackerAttackDto attacker) {
            placeholders.put("%attacker_id%", names.apply(attacker.attackerUniqueIdentifier()));
        }
        if (attack instanceof WeaponAttackDto weapon) {
            placeholders.put("%weapon_name%", WeaponLabels.name(weapon.itemStack()).orElse(""));
        }
        if (attack instanceof HazardAttackDto hazard) {
            placeholders.put("%weapon_name%", WeaponLabels.name(hazard.causeItemStack()).orElse(""));
            placeholders.put("%hazard%", DisplayValues.hazard(hazard.hazard()));
        }
        if (attack instanceof ProjectileAttackDto shot) {
            placeholders.put("%shot_distance%", String.format(Locale.ROOT, "%.1f", shot.distanceFromTarget()));
            placeholders.put("%shot_direction%", ShotDirections.label(shot.yawAngleAtShot(), compassPoints));
        }
        return placeholders;
    }

    /**
     * The hit and lethality badges. Plugin-authored markup, kept apart from the runtime values so
     * a template can inline them while everything else stays literal.
     */
    public static @NotNull Map<String, String> attackBadges(@NotNull AttackDto attack) {
        return Map.of(
                "%attack_was_hit%", attack.wasHit() ? "<green>Hit</green>" : "<red>Missed</red>",
                "%attack_was_lethal%", attack.wasLethal() ? "<dark_red>[LETHAL]</dark_red>" : "<yellow>[NON LETHAL]</yellow>"
        );
    }
}
