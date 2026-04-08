package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;

/**
 * Configuration for the Murder Clue Capture minigame.
 * <p>
 * Extends {@link MinigameConfig} and implements {@link ObjectMinigameConfig} for clue tracking.
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %collected%} - Number of clues collected</li>
 *   <li>{@code %total%} - Total number of clues</li>
 *   <li>{@code %remaining%} - Number of clues remaining</li>
 *   <li>{@code %clue_name%} - Name of the clue (in announcements)</li>
 * </ul>
 */
@Configurable(name = "GeneratedMurderClueCaptureMinigameConfig")
public class MurderClueCaptureMinigameConfig extends MinigameConfig implements ObjectMinigameConfig {

    // ObjectMinigameConfig fields (clue-specific overrides)
    @ConfigValue(fieldName = "clue-actionbar-format", comment = "ActionBar format. Placeholders: %time%, %collected%, %total%, %remaining%, %announcement%")
    private String clueActionbarFormat;

    @ConfigValue(fieldName = "announcement-clue-collected", comment = "Announcement shown in ActionBar when clue collected. Placeholders: %clue_name%, %collected%, %total%, %remaining%")
    private String announcementClueCollected;

    @ConfigValue(fieldName = "announcement-duration-ticks", comment = "How long announcements show in ticks (20 = 1 second)")
    private int announcementDurationTicks;

    @ConfigValue(fieldName = "message-clue-collected", comment = "Message shown when a clue is collected (MiniMessage format)")
    private String messageClueCollected;

    @ConfigValue(fieldName = "sound-clue-collected", comment = "Sound played when a clue is collected (empty to disable)")
    private String soundClueCollected;

    // Clue-specific fields
    @ConfigValue(fieldName = "show-clue-particles", comment = "Whether to show particles on clue locations")
    private boolean showClueParticles;

    @ConfigValue(fieldName = "clue-particle-type", comment = "Particle type for clue indicators")
    private String clueParticleType;

    @ConfigValue(fieldName = "show-crime-scene-borders", comment = "Whether to show crime scene borders during minigame")
    private boolean showCrimeSceneBorders;

    @ConfigValue(fieldName = "cancel-on-leave-scene", comment = "Whether leaving the crime scene cancels the minigame")
    private boolean cancelOnLeaveScene;

    @ConfigValue(fieldName = "message-leave-warning", comment = "Warning message when player is near scene boundary")
    private String messageLeaveWarning;

    // ObjectMinigameConfig implementation
    @Override
    public String getObjectActionbarFormat() { return clueActionbarFormat; }

    @Override
    public String getAnnouncementObjectCollected() { return announcementClueCollected; }

    @Override
    public int getAnnouncementDurationTicks() { return announcementDurationTicks; }

    @Override
    public String getMessageObjectCollected() { return messageClueCollected; }

    @Override
    public String getSoundObjectCollected() { return soundClueCollected; }

    // Clue-specific getters (aliased for backwards compatibility)
    public String getClueActionbarFormat() { return clueActionbarFormat; }
    public String getAnnouncementClueCollected() { return announcementClueCollected; }
    public String getMessageClueCollected() { return messageClueCollected; }
    public String getSoundClueCollected() { return soundClueCollected; }
    public boolean isShowClueParticles() { return showClueParticles; }
    public String getClueParticleType() { return clueParticleType; }
    public boolean isShowCrimeSceneBorders() { return showCrimeSceneBorders; }
    public boolean isCancelOnLeaveScene() { return cancelOnLeaveScene; }
    public String getMessageLeaveWarning() { return messageLeaveWarning; }
}
