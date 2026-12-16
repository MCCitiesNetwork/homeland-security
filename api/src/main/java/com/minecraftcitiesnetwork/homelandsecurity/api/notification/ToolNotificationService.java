package com.minecraftcitiesnetwork.homelandsecurity.api.notification;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Sends tool-related notifications to players.
 * <p>
 * Delivery semantics (online direct, offline fallback, {@code null} dropped) are inherited from
 * {@link NotificationService}. Every message template lives in the tool notifications config;
 * leaving a template blank disables that notification.
 */
public interface ToolNotificationService extends NotificationService {

    /**
     * Tells a player the tool they tried to use is still on cooldown.
     *
     * @param player      the player who tried to use the tool
     * @param tool        the tool on cooldown; its configured display name resolves into
     *                    {@code %tool_name%} keeping its formatting
     * @param remainingMs the remaining cooldown, resolved into {@code %remaining_time%}
     */
    void notifyCooldown(@NotNull Player player, @NotNull Tool<?> tool, long remainingMs);
}
