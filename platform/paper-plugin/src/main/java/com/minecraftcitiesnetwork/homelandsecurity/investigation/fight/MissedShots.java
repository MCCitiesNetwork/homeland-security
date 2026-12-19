package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.NearMiss;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotDetails;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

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

    /**
     * Records a shot that passed somebody, saying whether it was lawful: a shot past a duel partner
     * starts nothing, as one that hit them would not have.
     * <p>
     * The worker judges a shot off the main thread, so it is recorded a tick or more after it passed
     * them, and either of the two may have died in between. Each side's life is read as it was then:
     * the archer's in the life the arrow was loosed in, counting every death since up to now, and the
     * target's in the life it passed.
     *
     * @param lawfulness why it was no crime, or that it was, as it passed them: from {@link #lawfulness}
     * @param now the tick it is recorded on, at or after the tick it passed them
     */
    public static @NotNull AttackDto record(
            @NotNull FightManager fightManager,
            @NotNull Supplier<FightLimits> limits,
            @NotNull FirstExchangeObserver firstExchanges,
            @NotNull ShotSegment shot,
            @NotNull NearMiss miss,
            @NotNull Lawfulness lawfulness,
            @NotNull PlayerLives lives,
            long now) {
        ShotDetails details = shot.details();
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
        // A shot is fired by a player at a player, so each answers for themselves.
        if (dto instanceof RecordedAttack recorded) {
            recorded.answers(shot.shooter(), miss.victim(), lawfulness);
            // An arrow loosed before its archer died, passing somebody after, is of the life it was
            // loosed in. With no firing known, it is taken as fired on the tick it passed them.
            recorded.inLives(lives.lifeBegun(shot.shooter(), details.firedTick().orElse(shot.tick()), now),
                    lives.lifeStruck(miss.victim(), shot.tick()));
        }
        // The life each is in now, so a fight that has not seen the archer since she died knows the
        // arrow is of a life that ended: it tells nobody and holds her in no fight.
        FightRouting.recordDamage(fightManager, limits, dto, firstExchanges, lives::life);
        return dto;
    }

    /**
     * Why the shot was lawful where it passed them, or that it was a crime. Asked as soon as the near
     * miss is known and kept until it is recorded: a duel can end in between. With nothing to ask, or in
     * a world that has since unloaded, it was a crime: no world is looked up that nobody needs.
     */
    static @NotNull Lawfulness lawfulness(@NotNull LawfulHits lawful, @NotNull ShotSegment shot, @NotNull NearMiss miss) {
        if (lawful == LawfulHits.NONE) {
            return Lawfulness.CRIME;
        }
        return LocationDto.of(shot.world(), miss.closestX(), miss.closestY(), miss.closestZ()).asBukkitLocation()
                .map(near -> lawful.lawfulness(miss.victim(), miss.victim(), shot.shooter(), near))
                .orElse(Lawfulness.CRIME);
    }
}
