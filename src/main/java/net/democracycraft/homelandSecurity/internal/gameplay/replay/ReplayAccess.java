package net.democracycraft.homelandSecurity.internal.gameplay.replay;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Who may watch the replay of a case.
 * <p>
 * A replay shows every hit and every step of a fight, so it discloses as much as the case file. The
 * replay permission alone opens nothing: the viewer also has to be a detective on the case, or
 * somebody the case counts as part of its fight - the victim included - or hold the staff permission
 * that opens every case.
 * <p>
 * Asked in three places, so a case somebody may not watch is neither offered, shown nor started: the
 * command's case argument, the case screen's replay button, and the replay manager itself, which
 * every way into a replay passes through.
 */
public final class ReplayAccess {

    private ReplayAccess() {
    }

    /**
     * Whether this viewer may start or join the replay of this case.
     *
     * @param viewer        who wants to watch
     * @param investigation the case
     * @return true when they hold the replay permission and either may watch any case or were part
     *         of this one
     */
    public static boolean mayWatch(@NotNull Permissible viewer, @NotNull Investigation<?, ?> investigation) {
        if (!HomelandSecurityPermission.REPLAY.has(viewer)) {
            return false;
        }
        if (HomelandSecurityPermission.REPLAY_ANY.has(viewer)) {
            return true;
        }
        return viewer instanceof Player player && wasPartOf(player.getUniqueId(), investigation);
    }

    /**
     * Whether this player worked the case or was in its fight. Who was in the fight is the case's own
     * answer, {@link CaseAttribution#caseParticipantIds}, so a bystander the fight swept up but the
     * case does not count is not let in.
     */
    private static boolean wasPartOf(@NotNull UUID playerId, @NotNull Investigation<?, ?> investigation) {
        if (investigation.isDetective(playerId)) {
            return true;
        }
        return investigation instanceof MurderInvestigation murder
                && CaseAttribution.caseParticipantIds(murder.getFight(), murder.getVictim().getUniqueIdentifier())
                        .contains(playerId);
    }
}
