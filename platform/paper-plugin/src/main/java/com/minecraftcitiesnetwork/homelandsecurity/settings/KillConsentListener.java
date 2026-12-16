package com.minecraftcitiesnetwork.homelandsecurity.settings;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Forwards joins and quits to the {@link KillConsentManager}. */
public final class KillConsentListener implements Listener {

    private final @NotNull KillConsentManager service;

    public KillConsentListener(@NotNull KillConsentManager service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        service.playerJoined(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        service.playerQuit(event.getPlayer().getUniqueId());
    }
}
