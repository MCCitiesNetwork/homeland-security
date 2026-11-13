package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

/**
 * Who may jail somebody: a holder of {@code homelandsecurity.police.jail}, or staff with
 * {@code homelandsecurity.admin.tools}.
 * <p>
 * One answer for the jailing screens and every way in to them: the processing room's right-click,
 * a suspect's arrival, the custody hand-off when a suspect disconnects, and the staff routes. The
 * staff routes ask a wider admin node of their own as well.
 */
public final class Jailers {

    private Jailers() {
    }

    /** Whether {@code who} may jail a player. */
    public static boolean mayJail(@NotNull Permissible who) {
        return HomelandSecurityPermission.JAIL_PLAYER.has(who) || HomelandSecurityPermission.ADMIN_TOOLS.has(who);
    }
}
