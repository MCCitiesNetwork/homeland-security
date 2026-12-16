package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Forwards deaths and respawns to the {@link OwnDeathTargetResolver}. */
public final class OwnDeathListener implements Listener {

    private final @NotNull OwnDeathTargetResolver resolver;

    public OwnDeathListener(@NotNull OwnDeathTargetResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver, "resolver");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(@NotNull PlayerDeathEvent event) {
        resolver.playerDied(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(@NotNull PlayerRespawnEvent event) {
        resolver.playerRespawned(event.getPlayer().getUniqueId());
    }
}
