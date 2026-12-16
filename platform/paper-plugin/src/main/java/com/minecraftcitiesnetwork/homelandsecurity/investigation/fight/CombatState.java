package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Whether a player is presently in a fight with somebody, for the decisions that must not be made
 * mid-fight.
 * <p>
 * Read off the same open fight the engine would route their next hit into, so "in combat" means
 * exactly what the investigation engine already believes: a fight that has seen a hit inside the
 * configured inactivity window, and is not yet stale. Nothing new is tracked and no second timer
 * can drift from the first.
 *
 * <h2>Only hits between people count</h2>
 * A fight is opened by any damage at all, a fall and a zombie included, because the engine needs
 * the record either way. Those are not combat for this purpose - locking a player out of a choice
 * for two minutes because they misjudged a ledge would be a bug, not a safeguard - so a fight only
 * counts here when it holds a hit that a player dealt and this player was part of.
 */
public final class CombatState {

    private CombatState() {}

    /**
     * Whether this player is in a fight with another person right now.
     *
     * @param fightManager the live fight registry
     * @param limits       how long a fight stays open and how far a hit may be from it, asked at each call
     * @param server       used to tell a player attacker from a mob one
     * @param playerId     the player asking, or being asked about
     */
    public static boolean isInCombat(
            @NotNull FightManager fightManager,
            @NotNull Supplier<FightLimits> limits,
            @NotNull Server server,
            @NotNull UUID playerId) {

        return FightRouting.findOpenFightForParticipant(fightManager, limits, playerId)
                .map(fight -> isBetweenPeople(fight, server, playerId))
                .orElse(false);
    }

    private static boolean isBetweenPeople(@NotNull FightDto fight, @NotNull Server server, @NotNull UUID playerId) {
        // From after their own death in it. A killing that opens no case - a duel, a consented one -
        // leaves the fight open, and whoever died in it was held in combat for as long as anybody
        // kept it going: somebody killed under consent could not withdraw it once they were back.
        // And of the life they are in now, on their side of each hit: a burn somebody lit before they
        // died holds the player burning, not its lighter back in a life of their own.
        // A live fight is told of every death of a player in it, their own TNT's included; one read
        // back knows only the deaths its hits hold.
        OptionalInt held = fight instanceof FightDtoImp live ? live.presentLifeOf(playerId) : OptionalInt.empty();
        OptionalInt present = held.isPresent() ? held : HitLives.present(fight.attacks(), playerId);
        boolean fighting = false;
        for (AttackDto attack : fight.attacks()) {
            if (attack.wasLethal() && attack.wasHit() && playerId.equals(attack.victimUniqueIdentifier())) {
                fighting = false;
            } else if (!fighting && isBetweenPeople(attack, server, playerId, present)) {
                fighting = true;
            }
        }
        return fighting;
    }

    /**
     * Whether one hit was a person hitting a person, with this player on one end of it.
     * <p>
     * A pet's hit is its owner's, and a hit on a pet is a hit on its owner. An attacker is taken for
     * a player when the server has one online under that id, so a wolf whose owner has logged out
     * is a creature like any other. A killer who
     * logged out is not held against the victim: their fight goes stale on its own within the
     * inactivity window, and until then nobody is left to fight.
     */
    private static boolean isBetweenPeople(
            @NotNull AttackDto attack,
            @NotNull Server server,
            @NotNull UUID playerId,
            @NotNull OptionalInt present) {

        // Read off who answers, as blame and self-defence are: somebody whose wolf is fighting is
        // fighting, and so is somebody whose wolf is being hit. Lawful or not: a duel is a fight.
        return attack.answeringAttacker()
                .map(attacker -> isBetweenPeople(attack, attacker, server, playerId, present))
                .orElse(false);
    }

    private static boolean isBetweenPeople(
            @NotNull AttackDto attack,
            @NotNull UUID attacker,
            @NotNull Server server,
            @NotNull UUID playerId,
            @NotNull OptionalInt present) {
        // Only on the side of the hit that is of the life they are in now. Harm somebody left
        // behind when they died - a burn they lit, an arrow in flight - holds the one it lands on and
        // not them, back in a life of their own. But a pet does not die with its owner: its fight goes
        // on while they are dead, for the life that ended - its bites, the blows on it - and holds
        // them once they are back.
        boolean involvesPlayer = attacker.equals(playerId) && isOfLife(attack.attackerLife(), present)
                || attack.answeringVictim().equals(playerId) && isOfLife(attack.victimSideLife(), present)
                || isTheirPetsFightGoingOn(attack, playerId, present);

        // Their own swing counts without a lookup - they are plainly a player, and plainly fighting.
        boolean dealtByPerson = attacker.equals(playerId) || server.getPlayer(attacker) != null;

        return involvesPlayer && dealtByPerson;
    }

    /**
     * Whether a hit is their pet's, by it or on it, of the life before the one they are in: their
     * pet's fight that went on while they were dead. Read only after their death, as every hit here
     * is.
     */
    private static boolean isTheirPetsFightGoingOn(@NotNull AttackDto attack, @NotNull UUID playerId, @NotNull OptionalInt present) {
        return present.isPresent() && HitLives.isAPetHitOf(attack, playerId)
                && HitLives.of(attack, playerId).orElse(-1) == present.getAsInt() - 1;
    }

    /** Whether a side's life is the one the player is in now, or one of the two is not known. */
    private static boolean isOfLife(@NotNull OptionalInt life, @NotNull OptionalInt present) {
        return life.isEmpty() || present.isEmpty() || life.getAsInt() == present.getAsInt();
    }
}
