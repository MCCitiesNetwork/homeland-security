package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueManager;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeManager;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the scene feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface SceneHost extends InvestigationHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull DirectionService directionService();

    @NotNull DrivenItemClueManager drivenItemClueManager();

    @NotNull MinigameManager minigameManager();

    @NotNull MurderCrimeSceneConfig murderCrimeSceneConfig();

    @NotNull PacketBrushableManager packetBrushableManager();

    @NotNull PacketEventsAPI<?> packetEventsAPI();

    @NotNull PerformanceModeManager performanceModeManager();
}
