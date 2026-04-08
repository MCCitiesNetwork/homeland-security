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

    @ConfigValue(fieldName = "object-actionbar-format", comment = "ActionBar format for object tracking. Placeholders: %time%, %collected%, %total%, %remaining%, %announcement%")
    String getObjectActionbarFormat();

    @ConfigValue(fieldName = "announcement-object-collected", comment = "Announcement shown when an object is collected. Placeholders: %object_name%, %collected%, %total%, %remaining%")
    String getAnnouncementObjectCollected();

    @ConfigValue(fieldName = "announcement-duration-ticks", comment = "How long announcements show in ticks (20 = 1 second)")
    int getAnnouncementDurationTicks();

    @ConfigValue(fieldName = "message-object-collected", comment = "Message shown when an object is collected (MiniMessage format)")
    String getMessageObjectCollected();

    @ConfigValue(fieldName = "sound-object-collected", comment = "Sound played when an object is collected (empty to disable)")
    String getSoundObjectCollected();
}
