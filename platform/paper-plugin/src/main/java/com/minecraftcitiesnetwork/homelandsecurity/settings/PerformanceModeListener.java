package com.minecraftcitiesnetwork.homelandsecurity.settings;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Forwards joins and quits to the {@link PerformanceModeManager}. */
public final class PerformanceModeListener implements Listener {

    private final @NotNull PerformanceModeManager service;

    public PerformanceModeListener(@NotNull PerformanceModeManager service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        service.playerJoined(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        service.playerQuit(event.getPlayer().getUniqueId());
    }
}
