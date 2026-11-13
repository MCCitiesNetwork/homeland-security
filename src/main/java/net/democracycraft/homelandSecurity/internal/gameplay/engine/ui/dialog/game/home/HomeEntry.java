package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.VoidedListMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel.DuelChallengeMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.MyDebtsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.OutstandingDebtsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedBoardMenu;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * One button on Home, in the order Home lists them. Each needs a permission its own command checks
 * before it opens the same screen, any one of them where there are several, or none when the command
 * checks none.
 */
public enum HomeEntry {

    /** {@code /hs me}. */
    MY_STATUS(List.of(HomelandSecurityPermission.RECORD_CRIMINAL_SELF)),

    /** {@code /debt}. */
    MY_DEBTS(List.of(MyDebtsMenu.PERMISSION)),

    /** {@code /cases} and {@code /hs investigation}: {@link CaseBoardMenu#PERMISSIONS}. */
    CASE_BOARD(CaseBoardMenu.PERMISSIONS),

    /** {@code /hs calls}. */
    EMERGENCY_CALLS(List.of(HomelandSecurityPermission.DETECTIVE)),

    /** {@code /hs wanted}. */
    MOST_WANTED(List.of(WantedBoardMenu.PERMISSION)),

    /** {@code /hs player <name>}. */
    LOOK_UP(List.of(PlayerFileMenu.PERMISSION)),

    /** {@code /hs debts}. */
    OUTSTANDING_DEBTS(List.of(OutstandingDebtsMenu.PERMISSION)),

    /** {@code /hs voided}. */
    VOIDED(List.of(VoidedListMenu.PERMISSION)),

    /** {@code /hs duel}. */
    DUEL(List.of(DuelChallengeMenu.PERMISSION)),

    /** {@code /hs settings}, which checks no permission. */
    SETTINGS(List.of()),

    /** Admin Tools: what the {@code /hs admin} commands and {@code /hs reload} do. */
    ADMIN(List.of(HomelandSecurityPermission.ADMIN_TOOLS));

    private final @NotNull List<HomelandSecurityPermission> permissions;

    HomeEntry(@NotNull List<HomelandSecurityPermission> permissions) {
        this.permissions = permissions;
    }

    /** The permissions the entry needs any one of, or none when everyone may use it. */
    @NotNull List<HomelandSecurityPermission> permissions() {
        return permissions;
    }

    /** @param hasPermission whether the viewer holds a permission node */
    public boolean allows(@NotNull Predicate<String> hasPermission) {
        return permissions.isEmpty()
                || permissions.stream().anyMatch(permission -> hasPermission.test(permission.getPermission()));
    }

    /**
     * @param hasPermission whether the viewer holds a permission node
     * @return the entries the viewer may use, in the order Home lists them
     */
    public static @NotNull List<HomeEntry> allowed(@NotNull Predicate<String> hasPermission) {
        return Arrays.stream(values())
                .filter(entry -> entry.allows(hasPermission))
                .toList();
    }
}
