package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;

/**
 * Configuration for the Murder Clue Capture minigame.
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %collected%} - Number of clues collected</li>
 *   <li>{@code %total%} - Total number of clues</li>
 *   <li>{@code %remaining%} - Number of clues remaining</li>
 * </ul>
 */
@Configurable(name = "GeneratedMurderClueCaptureMinigameConfig")
public class MurderClueCaptureMinigameConfig extends MinigameConfig {

    @ConfigValue(fieldName = "clue-actionbar-format", comment = "ActionBar format. Placeholders: %time%, %collected%, %total%, %remaining%")
    private String clueActionbarFormat;

    @ConfigValue(fieldName = "message-clue-collected", comment = "Message shown when a clue is collected (MiniMessage format)")
    private String messageClueCollected;

    @ConfigValue(fieldName = "sound-clue-collected", comment = "Sound played when a clue is collected (empty to disable)")
    private String soundClueCollected;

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

    public String getClueActionbarFormat() { return clueActionbarFormat; }
    public String getMessageClueCollected() { return messageClueCollected; }
    public String getSoundClueCollected() { return soundClueCollected; }
    public boolean isShowClueParticles() { return showClueParticles; }
    public String getClueParticleType() { return clueParticleType; }
    public boolean isShowCrimeSceneBorders() { return showCrimeSceneBorders; }
    public boolean isCancelOnLeaveScene() { return cancelOnLeaveScene; }
    public String getMessageLeaveWarning() { return messageLeaveWarning; }
}
