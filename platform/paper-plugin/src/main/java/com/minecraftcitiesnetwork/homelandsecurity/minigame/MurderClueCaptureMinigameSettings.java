package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.LinkedHashMap;
import java.util.Map;


/**
 * Configuration for the Murder Clue Capture minigame.
 * <p>
 * Extends {@link MinigameSettings} and implements {@link ObjectMinigameSettings} for clue tracking.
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
public class MurderClueCaptureMinigameSettings extends MinigameSettings implements ObjectMinigameSettings {

    // ObjectMinigameSettings fields (clue-specific overrides)
    // Configurate sets each field after the object is made, and every key is required; the blank
    // start only keeps a field from ever being null.
    @Setting("clue-actionbar-format")
    @Required
    private @NotNull String clueActionbarFormat = "";

    @Setting("announcement-clue-collected")
    @Required
    private @NotNull String announcementClueCollected = "";

    @Setting("announcement-duration-ticks")
    private int announcementDurationTicks;

    @Setting("message-clue-collected")
    @Required
    private @NotNull String messageClueCollected = "";

    @Setting("sound-clue-collected")
    @Required
    private @NotNull String soundClueCollected = "";

    @Setting("all-found-line")
    @Required
    private @NotNull String allFoundLine = "";

    // Clue-specific fields
    @Setting("show-crime-scene-borders")
    private boolean showCrimeSceneBorders;

    // Reachability verification: the search opens by checking that every buried clue can be walked
    // to, and hands over the ones that cannot instead of leaving an unwinnable search.
    @Setting("actionbar-verifying-format")
    @Required
    private @NotNull String actionbarVerifyingFormat = "";

    @Setting("verification-timeout-ticks")
    private int verificationTimeoutTicks;

    @Setting("clue-sweep-margin-blocks")
    private double clueSweepMarginBlocks;

    // ObjectMinigameSettings implementation
    @Override
    public @NotNull String objectActionbarFormat() { return clueActionbarFormat; }

    @Override
    public @NotNull String announcementObjectCollected() { return announcementClueCollected; }

    @Override
    public int announcementDurationTicks() { return announcementDurationTicks; }

    @Override
    public @NotNull String messageObjectCollected() { return messageClueCollected; }

    @Override
    public @NotNull String soundObjectCollected() { return soundClueCollected; }

    // Clue-specific getters (aliased for backwards compatibility)
    public @NotNull String clueActionbarFormat() { return clueActionbarFormat; }
    public @NotNull String announcementClueCollected() { return announcementClueCollected; }
    public @NotNull String messageClueCollected() { return messageClueCollected; }
    public @NotNull String soundClueCollected() { return soundClueCollected; }
    public boolean isShowCrimeSceneBorders() { return showCrimeSceneBorders; }
    /** Sent when a search is begun again with every clue already brushed out and still held: it ends at once, won. */
    public @NotNull String allFoundLine() { return allFoundLine; }
    public @NotNull String actionbarVerifyingFormat() { return actionbarVerifyingFormat; }
    public int verificationTimeoutTicks() { return verificationTimeoutTicks; }
    /** How far past the scene's box, in blocks, a lost or called-off search looks for clue items on the ground. */
    public double clueSweepMarginBlocks() { return clueSweepMarginBlocks; }

    @Override
    public @NotNull Map<String, String> soundKeys() {
        Map<String, String> sounds = new LinkedHashMap<>(super.soundKeys());
        sounds.put("sound-clue-collected", soundClueCollected);
        return sounds;
    }
}
