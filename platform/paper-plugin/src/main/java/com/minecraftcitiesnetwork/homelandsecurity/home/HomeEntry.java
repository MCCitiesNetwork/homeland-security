package com.minecraftcitiesnetwork.homelandsecurity.home;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenu;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelChallengeMenu;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyCallsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.MyDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.OutstandingDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedBoardMenu;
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
    EMERGENCY_CALLS(EmergencyCallsMenu.PERMISSIONS),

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
                || permissions.stream().anyMatch(permission -> hasPermission.test(permission.permission()));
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
