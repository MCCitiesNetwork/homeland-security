package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.NearMiss;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotDetails;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotSegment;
import org.jetbrains.annotations.NotNull;

/**
 * Turns a shot that went past somebody into the attack that opens or joins a fight.
 * <p>
 * One function for arrows and guns, so both record the same shape and the same switch governs
 * both. Recorded at the point of closest approach, next to the person it was meant for: the old
 * code recorded the impact point, and a gunshot that stopped sixty blocks down range dragged the
 * fight's distance anchor there with it.
 * <p>
 * A miss is {@code wasHit = false} with no damage. It can open a fight, put the weapon at the scene,
 * and decide who started an exchange for self-defence purposes - firing on somebody is aggression
 * whether or not it connects. It can never make anyone a suspect or a killing blow: those need a
 * landed hit as evidence, not just an aimed one.
 */
public final class MissedShots {

    private MissedShots() {
    }

    public static @NotNull AttackDto record(
            @NotNull FightManager fightManager,
            @NotNull FirstExchangeObserver firstExchanges,
            @NotNull ShotSegment shot,
            @NotNull NearMiss miss) {
        ShotDetails details = shot.details() == null ? ShotDetails.NONE : shot.details();
        LocationDto where = LocationDto.of(shot.world(), miss.closestX(), miss.closestY(), miss.closestZ());
        AttackDto dto = ProjectileAttackDto.of(
                TimestampDto.now(),
                shot.shooter(),
                miss.victim(),
                where,
                false,
                0.0D,
                false,
                details.weaponBytes(),
                details.projectileBytes(),
                miss.alongBlocks(),
                details.yaw(),
                details.pitch());
        FightRouting.recordDamage(fightManager, dto, firstExchanges);
        return dto;
    }
}
