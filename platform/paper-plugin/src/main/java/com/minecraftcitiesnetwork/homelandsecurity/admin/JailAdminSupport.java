package com.minecraftcitiesnetwork.homelandsecurity.admin;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import java.util.Optional;

import java.util.List;
import java.util.function.Predicate;

/**
 * Shared plumbing for the admin jail commands.
 * <p>
 * The permissions they share and the jailing manager they wait on. A player argument goes through
 * {@code CommandPlayers.withTarget}, as every command's does.
 */
final class JailAdminSupport {

    /**
     * The admin gate and the jail-specific one together: the old layer checked the parent module's
     * permission before dispatching to the sub-module's own, and both still have to hold.
     */
    static final @NotNull List<HomelandSecurityPermission> PERMISSIONS =
            List.of(HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.ADMIN_JAIL);

    /** Whether a sender holds every one of {@link #PERMISSIONS}. */
    static final @NotNull Predicate<CommandSourceStack> GATE = CommandGates.allOf(PERMISSIONS);

    private JailAdminSupport() {
    }

    /**
     * Gets the jailing manager, or empty when the plugin has not finished starting.
     */
    static @NotNull Optional<JailingManager> jailingManager(@NotNull AdminHost plugin, @NotNull CommandSender sender) {
        try {
            return Optional.of(plugin.jailingManager());
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return Optional.empty();
        }
    }
}
