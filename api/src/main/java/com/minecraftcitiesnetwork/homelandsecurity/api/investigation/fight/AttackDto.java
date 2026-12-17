package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

public interface AttackDto extends Dto {

    @NotNull UUID uniqueIdentifier();

    @NotNull TimestampDto timestamp();

    @NotNull UUID victimUniqueIdentifier();

    @NotNull LocationDto location();

    boolean wasHit();

    double damage();

    boolean wasLethal();

    /**
     * Who answers for this attack: the player who dealt it, the owner of the pet that did, the
     * shooter of the projectile, whoever lit the explosion or put the victim in the hazard's way.
     * Empty when nobody does: a creature, a fall of their own, a trap nobody set off.
     * <p>
     * Worked out once, as the attack is recorded, by the one rule for it, and kept with the attack.
     * Blame, self-defence and the kill credit read this and work nothing out again: the attacker a
     * record names is who the victim fought and who a replay shows, which is not always who answers.
     * <p>
     * An attack recorded before this was kept answers for its own attacker, as it always did.
     */
    default @NotNull Optional<UUID> answeringAttacker() {
        return this instanceof AttackerAttackDto byAnAttacker
                ? Optional.of(byAnAttacker.attackerUniqueIdentifier())
                : Optional.empty();
    }

    /**
     * Who the attack was on, for blame and for who started what: the victim, or the owner of the pet
     * it landed on. Striking somebody's wolf is striking them.
     */
    default @NotNull UUID answeringVictim() {
        return victimUniqueIdentifier();
    }

    /**
     * Why killing the victim with this attack, there and then, would have been no crime - the two
     * were duelling, the victim had consented, it landed where no case is made - or that it would
     * have been one.
     * <p>
     * A duel can begin after the first blows and run out mid-fight, so this is a fact about each
     * attack and not about the fight. An attack recorded before it was kept is a {@link Lawfulness#CRIME}.
     */
    default @NotNull Lawfulness lawfulness() {
        return Lawfulness.CRIME;
    }

    /**
     * Whether killing the victim with this attack, there and then, would have been no crime.
     * <p>
     * A lawful attack is in the record, and nobody answers for it: its damage counts in the split as
     * the world's does. Whether it opens an exchange depends on why it was lawful: see
     * {@link Lawfulness}.
     */
    default boolean wasLawful() {
        return lawfulness().isLawful();
    }

    /**
     * Which life of whoever answers for this attack its harm was begun in, numbered by how many times
     * they had died since the server started: a burn they lit, an arrow they loosed before they died,
     * is of the life that ended, and so is a bite of their pet while they are dead. Only ever compared
     * with another life of the same player in the same fight. Empty for an attack stored before lives
     * were kept; an attack nobody answers for holds 0, which nothing reads.
     */
    default @NotNull OptionalInt attackerLife() {
        return OptionalInt.empty();
    }

    /**
     * Which life of whoever's side this attack is on it lands on, numbered as {@link #attackerLife}
     * is: the life they are living, or the one that just ended for a hit on their pet while they are
     * dead. Empty for an attack stored before lives were kept.
     */
    default @NotNull OptionalInt victimSideLife() {
        return OptionalInt.empty();
    }
}
