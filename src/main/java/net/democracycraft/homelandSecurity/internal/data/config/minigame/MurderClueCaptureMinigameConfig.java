package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;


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
@ConfigSerializable
public class MurderClueCaptureMinigameConfig extends MinigameConfig implements ObjectMinigameConfig {

    // ObjectMinigameConfig fields (clue-specific overrides)
    @Setting("clue-actionbar-format")
    private String clueActionbarFormat;

    @Setting("announcement-clue-collected")
    private String announcementClueCollected;

    @Setting("announcement-duration-ticks")
    private int announcementDurationTicks;

    @Setting("message-clue-collected")
    private String messageClueCollected;

    @Setting("sound-clue-collected")
    private String soundClueCollected;

    // Clue-specific fields
    @Setting("show-clue-particles")
    private boolean showClueParticles;

    @Setting("clue-particle-type")
    private String clueParticleType;

    @Setting("show-crime-scene-borders")
    private boolean showCrimeSceneBorders;

    @Setting("cancel-on-leave-scene")
    private boolean cancelOnLeaveScene;

    @Setting("message-leave-warning")
    private String messageLeaveWarning;

    // Reachability verification: the search opens by checking that every buried clue can be walked
    // to, and hands over the ones that cannot instead of leaving an unwinnable search.
    @Setting("actionbar-verifying-format")
    private String actionbarVerifyingFormat;

    @Setting("verification-timeout-ticks")
    private int verificationTimeoutTicks;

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
    public String getActionbarVerifyingFormat() { return actionbarVerifyingFormat; }
    public int getVerificationTimeoutTicks() { return verificationTimeoutTicks; }
}
