package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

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
     * @param server       used to tell a player attacker from a mob one
     * @param playerId     the player asking, or being asked about
     */
    public static boolean isInCombat(
            @NotNull FightManager fightManager,
            @NotNull Server server,
            @NotNull UUID playerId) {

        FightDto fight = FightRouting.findOpenFightForParticipant(fightManager, playerId);
        if (fight == null) {
            return false;
        }

        for (AttackDto attack : fight.getAttacks()) {
            if (attack instanceof AttackerAttackDto attackerAttack
                    && isBetweenPeople(attackerAttack, server, playerId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether one hit was a person hitting a person, with this player on one end of it.
     * <p>
     * An attacker is taken for a player when the server has one online under that id. A killer who
     * logged out is not held against the victim: their fight goes stale on its own within the
     * inactivity window, and until then nobody is left to fight.
     */
    private static boolean isBetweenPeople(
            @NotNull AttackerAttackDto attack,
            @NotNull Server server,
            @NotNull UUID playerId) {

        UUID attacker = attack.getAttackerUniqueIdentifier();
        boolean involvesPlayer = attacker.equals(playerId)
                || attack.getVictimUniqueIdentifier().equals(playerId);

        // Their own swing counts without a lookup - they are plainly a player, and plainly fighting.
        boolean dealtByPerson = attacker.equals(playerId) || server.getPlayer(attacker) != null;

        return involvesPlayer && dealtByPerson;
    }
}
