package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseDetectiveAssignedEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Forwards joins, quits and case assignments to the {@link DetectiveStepManagerImp}. */
public final class DetectiveStepListener implements Listener {

    private final @NotNull DetectiveStepManagerImp service;

    public DetectiveStepListener(@NotNull DetectiveStepManagerImp service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        service.trackDetective(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        service.untrackDetective(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDetectiveAssigned(@NotNull CaseDetectiveAssignedEvent event) {
        service.detectiveAssigned(event.detectiveUniqueIdentifier());
    }
}
