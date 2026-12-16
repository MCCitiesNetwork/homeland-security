package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A player told, as an attacker opened on somebody near them, that they may step in to defend.
 * <p>
 * Kept with the fight because stepping in is defence only for somebody who was told. Where a
 * bystander stood when the fight opened is in no hit, so it cannot be worked out afterwards.
 *
 * @param attacker      who opened on the victim
 * @param victim        who they opened on
 * @param bystander     who was told they may defend the victim
 * @param toldAtEpochMs when, on the wall clock
 * @param lives         which life of each of the three it was told in, numbered as
 *                      {@link AttackDto#attackerLife} is; empty for a notice stored before lives
 *                      were kept
 */
public record StepInNotice(@NotNull UUID attacker, @NotNull UUID victim, @NotNull UUID bystander, long toldAtEpochMs,
                           @NotNull Optional<Lives> lives) {

    public StepInNotice {
        Objects.requireNonNull(attacker, "attacker");
        Objects.requireNonNull(victim, "victim");
        Objects.requireNonNull(bystander, "bystander");
        Objects.requireNonNull(lives, "lives");
    }

    /** A notice that says nothing of lives, as one stored before they were kept. */
    public StepInNotice(@NotNull UUID attacker, @NotNull UUID victim, @NotNull UUID bystander, long toldAtEpochMs) {
        this(attacker, victim, bystander, toldAtEpochMs, Optional.empty());
    }

    /**
     * The life of each of the three a notice was told in: it tells that bystander, in that life,
     * that they may defend that life of the victim from that life of the attacker, and nothing more.
     *
     * @param attackerLife  the attacker's, off the opening blow
     * @param victimLife    the victim's, off the opening blow
     * @param bystanderLife the bystander's, as they were told
     */
    public record Lives(int attackerLife, int victimLife, int bystanderLife) {

        public Lives {
            if (attackerLife < 0 || victimLife < 0 || bystanderLife < 0) {
                throw new IllegalArgumentException("A life is 0 or more, not " + attackerLife + ", " + victimLife + " and " + bystanderLife);
            }
        }
    }
}
