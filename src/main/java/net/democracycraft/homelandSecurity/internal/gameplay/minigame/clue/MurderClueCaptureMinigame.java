package net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueExtractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueSearchStartEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.data.config.minigame.GeneratedMurderClueCaptureMinigameConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.AbstractObjectMinigame;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Minigame where the detective must capture all clues from a murder investigation
 * within a configurable time limit.
 */
public class MurderClueCaptureMinigame extends AbstractObjectMinigame<Clue<?>> {

    private final MurderInvestigation investigation;
    private final MurderCrimeScene crimeScene;
    private final GeneratedMurderClueCaptureMinigameConfig config;

    public MurderClueCaptureMinigame(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull MurderInvestigation investigation,
            @NotNull GeneratedMurderClueCaptureMinigameConfig config
    ) {
        super(plugin, player, config.getDurationSeconds());
        this.investigation = Objects.requireNonNull(investigation, "investigation");
        this.crimeScene = investigation.getCrimeScene();
        this.config = Objects.requireNonNull(config, "config");

        // Track all clues from the investigation
        for (Clue<?> clue : investigation.getClues()) {
            trackEntity(clue);
        }
    }

    @Override
    protected UUID getEntityId(@NotNull Clue<?> clue) {
        return clue.getUniqueIdentifier();
    }

    @Override
    protected String getActionbarFormat() {
        String format = config.getClueActionbarFormat();
        return (format != null && !format.isEmpty()) ? format : config.getActionbarFormat();
    }

    @Override
    protected String getActionbarPausedFormat() {
        return config.getActionbarPausedFormat();
    }

    @Override
    protected boolean isShowActionbar() {
        return config.isShowActionbar();
    }

    /**
     * Gets the murder investigation for this minigame.
     *
     * @return the investigation
     */
    public @NotNull MurderInvestigation getInvestigation() {
        return investigation;
    }

    /**
     * Collects a clue (called when player extracts from brushable).
     *
     * @param clue the clue that was collected
     */
    public void collectClue(@NotNull Clue<?> clue) {
        if (isEntityCompleted(clue)) {
            return;
        }

        // Play sound
        if (config.getSoundClueCollected() != null && !config.getSoundClueCollected().isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(config.getSoundClueCollected()),
                    Sound.Source.PLAYER,
                    1.0f,
                    1.0f
            ));
        }

        // Show message with placeholders
        String clueName = PlainTextComponentSerializer.plainText().serialize(clue.getKeyedDescribable().getName());
        Map<String, String> placeholders = getActionBarPlaceholders();
        placeholders.put("%clue_name%", clueName);

        String message = config.getMessageClueCollected();
        if (message != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                message = message.replace(entry.getKey(), entry.getValue());
            }
            player.sendMessage(MiniMessage.miniMessage().deserialize(message));
        }

        // Fire clue extract event
        ClueExtractEvent extractEvent = new ClueExtractEvent(player, clue, investigation);
        Bukkit.getPluginManager().callEvent(extractEvent);

        // Mark as complete
        onEntityComplete(clue);

        // Update display
        updateDisplay();
    }

    @Override
    protected void onStart() {
        // Fire the clue search start event
        ClueSearchStartEvent startEvent = new ClueSearchStartEvent(player, investigation, this);
        Bukkit.getPluginManager().callEvent(startEvent);

        if (startEvent.isCancelled()) {
            cancel();
            return;
        }

        // Send brushable packets to show clues
        crimeScene.sendBrushablePackets(player);
        crimeScene.activateBrushables();

        // Show borders if configured
        if (config.isShowCrimeSceneBorders()) {
            crimeScene.showBorders(player);
        }

        // Play start sound
        if (config.getSoundStart() != null && !config.getSoundStart().isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(config.getSoundStart()),
                    Sound.Source.PLAYER,
                    1.0f,
                    1.0f
            ));
        }

        // Show start message
        sendConfigMessage(config.getMessageStart());
    }

    @Override
    public void onComplete() {
        super.onComplete();

        // Play completion sound
        if (config.getSoundComplete() != null && !config.getSoundComplete().isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(config.getSoundComplete()),
                    Sound.Source.PLAYER,
                    1.0f,
                    1.2f
            ));
        }

        // Show completion message
        sendConfigMessage(config.getMessageComplete());

        // Award progress to the detective
        plugin.getInvestigationAccessHelper().awardAnalyzeEvidence(player, investigation);
    }

    @Override
    public void onTimeout() {
        super.onTimeout();

        // Play timeout sound
        if (config.getSoundTimeout() != null && !config.getSoundTimeout().isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(config.getSoundTimeout()),
                    Sound.Source.PLAYER,
                    1.0f,
                    0.5f
            ));
        }

        // Show timeout message
        sendConfigMessage(config.getMessageTimeout());
    }

    @Override
    protected void onCancel() {
        crimeScene.hideBorders(player);
    }

    @Override
    protected void cleanup() {
        super.cleanup();
        crimeScene.hideBorders(player);
    }

    @Override
    protected Map<String, String> getActionBarPlaceholders() {
        Map<String, String> placeholders = super.getActionBarPlaceholders();
        placeholders.put("%collected%", String.valueOf(getCompletedEntityCount()));
        placeholders.put("%total%", String.valueOf(getTrackedEntityCount()));
        placeholders.put("%remaining%", String.valueOf(getRemainingEntityCount()));
        return placeholders;
    }

    private void sendConfigMessage(String message) {
        if (message == null || message.isEmpty()) return;

        Map<String, String> placeholders = getActionBarPlaceholders();
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace(entry.getKey(), entry.getValue());
        }
        player.sendMessage(MiniMessage.miniMessage().deserialize(message));
    }
}
