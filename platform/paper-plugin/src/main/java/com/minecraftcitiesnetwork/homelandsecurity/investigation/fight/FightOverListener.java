package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.NotNull;

/** Tells a player who died in a fight that it is over once they respawn, and forgets them when they quit. */
public final class FightOverListener implements Listener {

    private final @NotNull FightOverNotices notices;

    public FightOverListener(@NotNull FightOverNotices notices) {
        this.notices = notices;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(@NotNull PlayerRespawnEvent event) {
        notices.respawned(event.getPlayer());
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        notices.left(event.getPlayer().getUniqueId());
    }
}
