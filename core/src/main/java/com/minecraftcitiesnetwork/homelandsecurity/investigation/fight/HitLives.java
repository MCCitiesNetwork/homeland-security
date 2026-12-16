package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Reads which life of a player a hit is of, as the recorder stored it ({@link AttackDto#attackerLife},
 * {@link AttackDto#victimSideLife}). Nothing here counts deaths in a fight: a life is a number on the
 * hit, and two lives are the same life when their numbers are equal.
 */
public final class HitLives {

    private HitLives() {
    }

    /**
     * The life of this player on this hit: the attacker's life when they answer for it, the victim
     * side's when it is on their side. Empty when they are on neither side by name - a pet dealt it,
     * or was struck, for its owner - or when the hit was stored before lives were kept.
     */
    public static @NotNull OptionalInt of(@NotNull AttackDto attack, @NotNull UUID player) {
        if (attack.answeringAttacker().equals(Optional.of(player))) {
            return attack.attackerLife();
        }
        if (player.equals(attack.answeringVictim())) {
            return attack.victimSideLife();
        }
        return OptionalInt.empty();
    }

    /**
     * Whether a hit is by or on this owner's pet: dealt by a creature they answer for, or landing on
     * a creature whose side they are on.
     */
    public static boolean isAPetHitOf(@NotNull AttackDto attack, @NotNull UUID owner) {
        boolean byThePet = attack.answeringAttacker().equals(Optional.of(owner))
                && attack instanceof AttackerAttackDto dealt && !owner.equals(dealt.attackerUniqueIdentifier());
        boolean onThePet = owner.equals(attack.answeringVictim()) && !owner.equals(attack.victimUniqueIdentifier());
        return byThePet || onThePet;
    }

    /** Whether these two answer for the two sides of a hit, either way round. */
    public static boolean isBetween(@NotNull AttackDto attack, @NotNull UUID one, @NotNull UUID other) {
        Optional<UUID> attacker = attack.answeringAttacker();
        UUID victim = attack.answeringVictim();
        return attacker.equals(Optional.of(one)) && victim.equals(other) || attacker.equals(Optional.of(other)) && victim.equals(one);
    }

    /** Whether the hit says the life of both its sides, as every hit recorded since V12 does. */
    public static boolean isRecorded(@NotNull AttackDto attack) {
        return attack.attackerLife().isPresent() && attack.victimSideLife().isPresent();
    }

    /**
     * The life a hit shows this player to be in from then on: their life on it, or the next one on a
     * blow that killed them. Empty when it says nothing of them.
     */
    public static @NotNull OptionalInt after(@NotNull AttackDto attack, @NotNull UUID player) {
        OptionalInt life = of(attack, player);
        if (life.isEmpty()) {
            return life;
        }
        boolean killedThem = attack.wasLethal() && attack.wasHit() && player.equals(attack.victimUniqueIdentifier());
        return killedThem ? OptionalInt.of(life.getAsInt() + 1) : life;
    }

    /**
     * The latest life these hits show this player to be in: the one they are living as far as the
     * fight knows. A death the fight does not hold - their own TNT, which is written nowhere - is not
     * seen until a hit of their next life is. Empty when no hit says anything of them.
     */
    public static @NotNull OptionalInt present(@NotNull Collection<AttackDto> attacks, @NotNull UUID player) {
        return attacks.stream()
                .map(attack -> after(attack, player))
                .filter(OptionalInt::isPresent)
                .mapToInt(OptionalInt::getAsInt)
                .max();
    }
}
