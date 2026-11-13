package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.permission.Permission;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Shared plumbing for the admin jail commands.
 * <p>
 * The permission they share and the jailing manager they wait on. A player argument goes through
 * {@code CommandPlayers.withTarget}, as every command's does.
 */
final class JailAdminSupport {

    /**
     * The admin gate and the jail-specific one together: the old layer checked the parent module's
     * permission before dispatching to the sub-module's own, and both still have to hold.
     */
    static final @NotNull Permission PERMISSION = Permission
            .permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())
            .and(Permission.permission(HomelandSecurityPermission.ADMIN_JAIL.getPermission()));

    private JailAdminSupport() {
    }

    /**
     * Gets the jailing manager, or null when the plugin has not finished starting.
     */
    static @Nullable JailingManager jailingManager(@NotNull HomelandSecurity plugin, @NotNull CommandSender sender) {
        try {
            return plugin.getJailingManager();
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return null;
        }
    }
}
