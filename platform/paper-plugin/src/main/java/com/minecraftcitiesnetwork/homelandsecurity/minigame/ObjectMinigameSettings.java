package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import org.jetbrains.annotations.NotNull;


/**
 * Configuration interface for minigames that track objects/entities.
 * <p>
 * Object tracking placeholders:
 * <ul>
 *   <li>{@code %collected%} - Number of objects collected/completed</li>
 *   <li>{@code %total%} - Total number of objects</li>
 *   <li>{@code %remaining%} - Number of objects remaining</li>
 * </ul>
 */
public interface ObjectMinigameSettings {

    @NotNull String objectActionbarFormat();

    @NotNull String announcementObjectCollected();

    int announcementDurationTicks();

    @NotNull String messageObjectCollected();

    @NotNull String soundObjectCollected();
}
