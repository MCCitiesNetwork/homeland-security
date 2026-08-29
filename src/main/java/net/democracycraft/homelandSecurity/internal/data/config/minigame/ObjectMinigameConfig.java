package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;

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

    @ConfigValue(fieldName = "announcement-duration-ticks", comment = "How long announcements show in ticks (20 = 1 second)")
    int getAnnouncementDurationTicks();

    String getMessageObjectCollected();

    String getSoundObjectCollected();
}
