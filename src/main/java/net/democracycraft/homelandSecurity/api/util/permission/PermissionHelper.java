package net.democracycraft.homelandSecurity.api.util.permission;

import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

/**
 * Helper class for checking crime-related permissions.
 * Provides convenient methods for common permission checks.
 */
public final class PermissionHelper {

    private PermissionHelper() {
        // Utility class - prevent instantiation
    }

    // ==================== Role Checks ====================

    /**
     * Checks if the player is a detective.
     */
    public static boolean isDetective(@NotNull Player player) {
        return CrimePermission.DETECTIVE.has(player);
    }

    /**
     * Checks if the player is a police officer.
     */
    public static boolean isOfficer(@NotNull Player player) {
        return CrimePermission.OFFICER.has(player);
    }

    /**
     * Checks if the player is any type of law enforcement (detective or officer).
     */
    public static boolean isLawEnforcement(@NotNull Player player) {
        return isDetective(player) || isOfficer(player);
    }

    // ==================== Permission Checks ====================

    /**
     * Checks if the permissible has the given permission.
     */
    public static boolean hasPermission(@NotNull Permissible permissible, @NotNull CrimePermission permission) {
        return permission.has(permissible);
    }

    /**
     * Checks if the permissible has all of the given permissions.
     */
    public static boolean hasAllPermissions(@NotNull Permissible permissible, @NotNull CrimePermission... permissions) {
        for (CrimePermission permission : permissions) {
            if (!permission.has(permissible)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if the permissible has any of the given permissions.
     */
    public static boolean hasAnyPermission(@NotNull Permissible permissible, @NotNull CrimePermission... permissions) {
        for (CrimePermission permission : permissions) {
            if (permission.has(permissible)) {
                return true;
            }
        }
        return false;
    }

    // ==================== Specific Checks ====================

    public static boolean canViewCases(@NotNull Player player) {
        return CrimePermission.CASES_VIEW.has(player);
    }

    public static boolean canClaimCases(@NotNull Player player) {
        return CrimePermission.CASES_CLAIM.has(player);
    }

    public static boolean canDropCases(@NotNull Player player) {
        return CrimePermission.CASES_DROP.has(player);
    }

    public static boolean canViewWanted(@NotNull Player player) {
        return CrimePermission.WANTED_VIEW.has(player);
    }

    public static boolean canAssignWanted(@NotNull Player player) {
        return CrimePermission.WANTED_ASSIGN.has(player);
    }

    public static boolean canCreateWanted(@NotNull Player player) {
        return CrimePermission.WANTED_CREATE.has(player);
    }

    public static boolean canViewOwnProfile(@NotNull Player player) {
        return CrimePermission.PROFILE_VIEW.has(player);
    }

    public static boolean canViewOthersProfile(@NotNull Player player) {
        return CrimePermission.PROFILE_VIEW_OTHERS.has(player);
    }

    public static boolean canViewRecords(@NotNull Player player) {
        return CrimePermission.RECORDS_VIEW.has(player);
    }

    public static boolean canArchiveRecords(@NotNull Player player) {
        return CrimePermission.RECORDS_ARCHIVE.has(player);
    }

    public static boolean canAccessArchivedRecords(@NotNull Player player) {
        return CrimePermission.RECORDS_ARCHIVE_ACCESS.has(player);
    }

    public static boolean canPayBail(@NotNull Player player) {
        return CrimePermission.JAIL_BAIL_PAY.has(player);
    }

    public static boolean canSetBail(@NotNull Player player) {
        return CrimePermission.JAIL_BAIL_SET.has(player);
    }

    public static boolean hasAdminTools(@NotNull Player player) {
        return CrimePermission.ADMIN_TOOLS.has(player);
    }

    public static boolean hasConsent(@NotNull Player player) {
        return CrimePermission.PLAYER_CONSENT.has(player);
    }

    /**
     * Checks if the player can override investigation access restrictions.
     * Players with this permission can view any investigation without being assigned.
     *
     * @param player the player to check
     * @return true if the player can override investigation restrictions
     */
    public static boolean canOverrideInvestigation(@NotNull Player player) {
        return CrimePermission.INVESTIGATION_OVERRIDE.has(player);
    }
}
