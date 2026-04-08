package net.democracycraft.homelandSecurity.api.util.permission;

import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

/**
 * Enumeration of all permissions used by the HomelandSecurity plugin.
 * <p>
 * Permissions follow the format: {@code democracycrime.<category>.<action>}
 */
public enum CrimePermission {

    // ==================== Player Permissions ====================
    /**
     * Permission to give consent for crime-related actions.
     */
    PLAYER_CONSENT("democracycrime.player.consent"),

    // ==================== Jail Permissions ====================
    /**
     * Permission to pay bail to get out of jail.
     */
    JAIL_BAIL_PAY("democracycrime.jail.bail.pay"),

    /**
     * Permission to set bail amounts for jailed players.
     */
    JAIL_BAIL_SET("democracycrime.jail.bail.set"),

    /**
     * Permission to jail a player with wanted level greater than 0.
     */
    JAIL_PLAYER("democracycrime.police.jail"),

    // ==================== Cases Permissions ====================
    /**
     * Permission to view cases.
     */
    CASES_VIEW("democracycrime.cases.view"),

    /**
     * Permission to claim a case for investigation.
     */
    CASES_CLAIM("democracycrime.cases.claim"),

    /**
     * Permission to drop a claimed case.
     */
    CASES_DROP("democracycrime.cases.drop"),

    // ==================== Wanted Permissions ====================
    /**
     * Permission to view wanted players.
     */
    WANTED_VIEW("democracycrime.wanted.view"),

    /**
     * Permission to assign wanted levels to players.
     */
    WANTED_ASSIGN("democracycrime.wanted.assign"),

    /**
     * Permission to create new wanted entries.
     */
    WANTED_CREATE("democracycrime.wanted.create"),

    // ==================== Profile Permissions ====================
    /**
     * Permission to view own criminal profile.
     */
    PROFILE_VIEW("democracycrime.profile.view"),

    /**
     * Permission to view other players' criminal profiles.
     */
    PROFILE_VIEW_OTHERS("democracycrime.profile.view.others"),

    // ==================== Records Permissions ====================
    /**
     * Permission to view criminal records.
     */
    RECORDS_VIEW("democracycrime.records.view"),

    /**
     * Permission to archive criminal records.
     */
    RECORDS_ARCHIVE("democracycrime.records.archive"),

    /**
     * Permission to access archived records.
     */
    RECORDS_ARCHIVE_ACCESS("democracycrime.records.archiveaccess"),

    // ==================== Admin Permissions ====================
    /**
     * Permission to use admin tools.
     */
    ADMIN_TOOLS("democracycrime.admin.tools"),

    /**
     * Permission to manage minigames (pause, resume, cancel, etc.).
     */
    ADMIN_MINIGAME("democracycrime.admin.minigame"),

    /**
     * Permission to force activate crime scenes on any investigation.
     * Allows reactivating scenes on SOLVED or COLD cases for review purposes.
     */
    ADMIN_SCENE_FORCE("democracycrime.admin.scene.force"),

    // ==================== Role Permissions ====================
    /**
     * Permission that defines a player as a detective.
     */
    DETECTIVE("democracycrime.detective"),

    /**
     * Permission that defines a player as a police officer.
     */
    OFFICER("democracycrime.officer"),

    // ==================== Investigation Permissions ====================
    /**
     * Permission to override investigation access restrictions.
     * Players with this permission can view any investigation without being assigned.
     */
    INVESTIGATION_OVERRIDE("democracycrime.investigation.override");

    private final String permission;

    CrimePermission(@NotNull String permission) {
        this.permission = permission;
    }

    /**
     * Gets the permission string.
     *
     * @return the permission node string
     */
    public @NotNull String getPermission() {
        return permission;
    }

    /**
     * Checks if the given permissible has this permission.
     *
     * @param permissible the permissible to check (usually a Player)
     * @return true if the permissible has this permission
     */
    public boolean has(@NotNull Permissible permissible) {
        return permissible.hasPermission(permission);
    }

    /**
     * Checks if the given player has this permission.
     *
     * @param player the player to check
     * @return true if the player has this permission
     */
    public boolean has(@NotNull Player player) {
        return player.hasPermission(permission);
    }

    @Override
    public String toString() {
        return permission;
    }
}
