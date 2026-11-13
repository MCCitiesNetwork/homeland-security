package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.util.NameLookups;
import net.democracycraft.homelandSecurity.internal.util.weapon.ShotDirections;
import net.democracycraft.homelandSecurity.internal.util.weapon.WeaponLabels;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * The one way an attack opens its detail screen, so the attack log and the audit menu show the
 * same {@link WeaponAttackMenu} rather than each building their own. Pushes onto the
 * {@link MenuNavigator} trail, so the detail's Back returns to whichever list opened it.
 */
public final class AttackDetailMenus {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("HH:mm:ss");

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
    public static void open(@NotNull HomelandSecurity plugin, @NotNull Player viewer, @NotNull AttackDto attack) {
        if (!hasDetail(attack) || !(attack instanceof AttackerAttackDto weaponAttack)) {
            return;
        }

        List<String> compassPoints =
                plugin.getInvestigationMenuConfigProvider().getWeaponAttackMenuConfig().compassPoints();
        UUID attackerId = weaponAttack.getAttackerUniqueIdentifier();
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP,
                NameLookups.players(plugin, List.of(attackerId)), names -> {
                    String attackerName = PlayerNames.displayName(attackerId, names.get(attackerId));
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
        placeholders.put("%attack_id%", CaseReference.of(attack.getUniqueIdentifier()));
        placeholders.put("%attack_time%", DATE_FORMAT.format(new Date(attack.getTimestamp().toEpochMilliUtc())));
        placeholders.put("%attack_damage%", String.format("%.1f", attack.getDamage()));
        String victimName = names.apply(attack.getVictimUniqueIdentifier());
        placeholders.put("%victim_id%", victimName);
        placeholders.put("%victim_name%", victimName);
        placeholders.put("%attack_location%", String.format("X: %.1f, Y: %.1f, Z: %.1f",
                attack.getLocation().x(),
                attack.getLocation().y(),
                attack.getLocation().z()));
        if (attack instanceof AttackerAttackDto attacker) {
            placeholders.put("%attacker_id%", names.apply(attacker.getAttackerUniqueIdentifier()));
        }
        if (attack instanceof WeaponAttackDto weapon) {
            placeholders.put("%weapon_name%", WeaponLabels.name(weapon.getItemStack()).orElse(""));
        }
        if (attack instanceof HazardAttackDto hazard) {
            placeholders.put("%weapon_name%", WeaponLabels.name(hazard.getCauseItemStack()).orElse(""));
            placeholders.put("%hazard%", DisplayValues.hazard(hazard.getHazard()));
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
