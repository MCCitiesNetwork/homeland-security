package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * What a weapon plugin knows about a hit that the Bukkit damage event does not: which item really
 * dealt it, where it was fired from, how far it flew and which way the shooter was facing.
 * <p>
 * No plugin types in here. The integration that builds one is the only class allowed to see them;
 * this record is what crosses into the recording path.
 *
 * @param attacker     who dealt the hit
 * @param victim       who took it
 * @param weaponBytes  the weapon as it was when fired, from the hand that fired it
 * @param projectile   true for a bullet or an explosion, false for a melee swing
 * @param origin       where the shot was fired from, or the attacker's eyes for a swing
 * @param distance     from the origin to the victim, in blocks
 * @param yaw          the shooter's yaw when they fired
 * @param pitch        the shooter's pitch when they fired
 * @param tick         the server tick the hit was reported on; a hit read on a later tick is stale
 */
public record WeaponHit(
        @NotNull UUID attacker,
        @NotNull UUID victim,
        byte @NotNull [] weaponBytes,
        boolean projectile,
        @NotNull LocationDto origin,
        double distance,
        float yaw,
        float pitch,
        long tick
) {
}
