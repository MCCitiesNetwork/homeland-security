package com.minecraftcitiesnetwork.homelandsecurity.guide;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Forwards quits and world changes to the {@link DirectionServiceImp}. */
public final class DirectionListener implements Listener {

    private final @NotNull DirectionServiceImp service;

    public DirectionListener(@NotNull DirectionServiceImp service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        service.playerQuit(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerChangedWorld(@NotNull PlayerChangedWorldEvent event) {
        service.playerChangedWorld(event.getPlayer());
    }
}
