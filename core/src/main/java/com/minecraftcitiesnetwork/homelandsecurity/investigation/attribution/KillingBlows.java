package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Marks which recorded hit a death was the end of.
 * <p>
 * Only a death knows a death happened, so this is called from the death and nowhere else. The hit
 * itself cannot tell: the damage handler runs before the event has finished resolving, so a hit
 * that looks fatal is regularly one the victim walks away from - a later handler cancels it, or a
 * totem or absorption catches them.
 */
public final class KillingBlows {

    private KillingBlows() {
    }

    /**
     * Marks the hit this victim died to, if the fight holds one.
     * <p>
     * The last hit they took, provided it was recent enough to have been what killed them. Somebody
     * beaten to their last heart who then walks off and drowns half an hour later did not die to
     * that beating, and the hit that is still on record must not be dressed up as the killing blow.
     *
     * @param fight            the fight the death closed
     * @param victimUniqueIdentifier the deceased
     * @param rule             how recent a hit has to be to have been part of the death
     * @param diedAt           when they died, read off the same clock the hits were stamped with
     */
    public static void stamp(
            @NotNull FightDto fight,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull AttributionRule rule,
            @NotNull TimestampDto diedAt
    ) {
        // The hits on them since the blow that last killed them. Not blame's filter: that reads the
        // life the killing blow ended, and this blow is not marked yet, so it read the life their
        // last death ended and stamped that blow again - a duel ended by a death, and the next kill
        // between the two at once, opened no case.
        List<AttackDto> onThem = fight.attacks().stream()
                .filter(AttackDto::wasHit)
                .filter(attack -> victimUniqueIdentifier.equals(attack.victimUniqueIdentifier()))
                .toList();
        int lastDeath = LethalAttacks.lastLethalIndexOn(onThem, victimUniqueIdentifier, onThem.size()).orElse(-1);
        List<AttackDto> landed = onThem.subList(lastDeath + 1, onThem.size());

        if (landed.isEmpty()) {
            return;
        }

        AttackDto last = landed.get(landed.size() - 1);

        // Both sides of this subtraction come from TimestampDto, and that matters. It is built from
        // Calendar.getInstance() - local wall-clock fields - and read back through toEpochMilliUtc
        // as though they were UTC, so its epoch is out by the server's offset. Against
        // System.currentTimeMillis() the gap west of UTC is hours, no hit is ever close enough to
        // be the killing blow, and every case opens with nobody in it. Compared with itself the
        // offset cancels.
        long sinceLastHitMs = diedAt.toEpochMilliUtc() - last.timestamp().toEpochMilliUtc();
        if (rule.windowMs() > 0L && sinceLastHitMs > rule.windowMs()) {
            return; // nothing recorded is close enough to be what killed them
        }

        if (last instanceof RecordedAttack attack) {
            attack.markLethal();
        }
    }
}
