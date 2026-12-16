package com.minecraftcitiesnetwork.homelandsecurity.duel;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Forwards quits to the {@link DuelManager}. */
public final class DuelListener implements Listener {

    private final @NotNull DuelManager service;

    public DuelListener(@NotNull DuelManager service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        service.playerQuit(event.getPlayer().getUniqueId());
    }
}
