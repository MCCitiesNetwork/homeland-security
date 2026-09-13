package net.democracycraft.homelandSecurity.internal.data.config.minigame;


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
public interface ObjectMinigameConfig {

    String getObjectActionbarFormat();

    String getAnnouncementObjectCollected();

    int getAnnouncementDurationTicks();

    String getMessageObjectCollected();

    String getSoundObjectCollected();
}
