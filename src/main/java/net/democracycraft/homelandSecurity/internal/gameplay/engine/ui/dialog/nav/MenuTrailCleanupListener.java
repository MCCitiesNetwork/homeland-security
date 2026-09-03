package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Drops a player's menu trail when they leave, so {@link MenuNavigator} does not hold their case
 * open for the rest of the server's life.
 */
public class MenuTrailCleanupListener implements Listener {

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        MenuNavigator.forget(event.getPlayer());
    }
}
