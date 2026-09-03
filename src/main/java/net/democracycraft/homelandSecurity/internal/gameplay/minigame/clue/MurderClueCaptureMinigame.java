package net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueExtractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueSearchStartEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.data.config.minigame.GeneratedMurderClueCaptureMinigameConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.AbstractObjectMinigame;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
        this.crimeScene = investigation.getCrimeScene()
                .orElseGet(() -> (MurderCrimeScene) plugin.getCrimeSceneManager().activateScene(investigation));
        this.config = Objects.requireNonNull(config, "config");

        // Track only ItemClues from the investigation (excludes corpse and other non-brushable clues)
        for (Clue<?> clue : investigation.getClues()) {
            if (clue instanceof ItemClue) {
                trackEntity(clue);
            }
        }
    }

    @Override
    protected @NotNull UUID getEntityId(@NotNull Clue<?> clue) {
        return clue.getUniqueIdentifier();
    }

    @Override
    protected @NotNull String getActionbarFormat() {
        String format = config.getClueActionbarFormat();
        return (format != null && !format.isEmpty()) ? format : config.getActionbarFormat();
    }

    @Override
    protected @NotNull String getActionbarPausedFormat() {
        return config.getActionbarPausedFormat();
    }

    @Override
    protected boolean isShowActionbar() {
        return config.isShowActionbar();
    }

    @Override
    protected @NotNull String getTitleMiniMessage() {
        return config.getTitleMiniMessage();
    }

    @Override
    protected @NotNull String getSubtitleMiniMessage() {
        return config.getSubtitleMiniMessage();
    }

    @Override
    protected int getTitleFadeInTicks() {
        return config.getTitleFadeInTicks();
    }

    @Override
    protected int getTitleStayTicks() {
        return config.getTitleStayTicks();
    }

    @Override
    protected int getTitleFadeOutTicks() {
        return config.getTitleFadeOutTicks();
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

        // Mark as complete first so counts are updated
        onEntityComplete(clue);

        // Play sound
        String soundClueCollected = config.getSoundClueCollected();
        if (soundClueCollected != null && !soundClueCollected.isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(soundClueCollected),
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
        if (message != null && !message.isEmpty()) {
            player.sendMessage(MiniMessageUtil.parseOrPlain(message, placeholders));
        }

        // Show announcement in ActionBar with collected count
        String announcementFormat = config.getAnnouncementClueCollected();
        if (announcementFormat != null && !announcementFormat.isEmpty()) {
            String announcement = announcementFormat
                    .replace("%clue_name%", clueName)
                    .replace("%collected%", String.valueOf(getCompletedEntityCount()))
                    .replace("%total%", String.valueOf(getTrackedEntityCount()))
                    .replace("%remaining%", String.valueOf(getRemainingEntityCount()));

            int duration = config.getAnnouncementDurationTicks();
            showAnnouncement(announcement, duration > 0 ? duration : 40);
        }

        // Fire clue extract event
        ClueExtractEvent extractEvent = new ClueExtractEvent(player, clue, investigation);
        extractEvent.callEvent();
    }

    @Override
    protected void onStart() {
        // Fire the clue search start event
        ClueSearchStartEvent startEvent = new ClueSearchStartEvent(player, investigation, this);
        startEvent.callEvent();

        if (startEvent.isCancelled()) {
            cancel();
            return;
        }

        // The corpse is a registered clue and divides the brushing award, but it is examined at the
        // body instead of being brushed out of the ground - counting it as brushed when the search
        // begins is what lets brushing the remaining clues add up to the configured total.
        plugin.getInvestigationAccessHelper().awardBrushClue(player, investigation, investigation.getCorpse());

        // Activate brushables first (places suspicious sand), then send fake block packets
        crimeScene.activateBrushables();
        crimeScene.sendBrushablePackets(player);

        // The search narrows the world to this case: every other scene's corpse hides for the
        // searcher until the run ends - cleanup() lifts it on every ending, admin cancel included.
        plugin.getPerformanceModeManager().setCorpseFocus(player, investigation.getUniqueIdentifier());

        // Show borders if configured
        if (config.isShowCrimeSceneBorders()) {
            crimeScene.showBorders(player);
        }

        // Play start sound
        String soundStart = config.getSoundStart();
        if (soundStart != null && !soundStart.isEmpty()) {

            player.playSound(Sound.sound(
                    Key.key(soundStart),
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
        String soundComplete = config.getSoundComplete();
        if (soundComplete != null && !soundComplete.isEmpty()) {
            player.playSound(Sound.sound(
                    Key.key(soundComplete),
                    Sound.Source.PLAYER,
                    1.0f,
                    1.2f
            ));
        }

        // Show completion message
        sendConfigMessage(config.getMessageComplete());


        investigation.setStatus(InvestigationStatus.SEARCHED);
    }

    @Override
    public void onTimeout() {
        super.onTimeout();

        // Play timeout sound
        String soundTimeout = config.getSoundTimeout();
        if (soundTimeout != null && !soundTimeout.isEmpty()) {

            player.playSound(Sound.sound(
                    Key.key(soundTimeout),
                    Sound.Source.PLAYER,
                    1.0f,
                    0.5f
            ));
        }

        // Show timeout message
        sendConfigMessage(config.getMessageTimeout());

        cleanRetrievedClues();

        crimeScene.deactivateBrushables();

        // A timed-out search is a failed case, not a step toward solving it: straight to COLD,
        // never through SEARCHED, so the step chain cannot read the failure as progress.
        // Only while the search still belongs to the case: a searcher dropped or released while
        // the clock ran has no claim left to fail, and whoever holds the case now must not watch
        // it go cold for a run that was never theirs.
        if (investigation.isDetective(player.getUniqueId())) {
            plugin.getInvestigationLifecycleService().failSearch(investigation, "clue search timed out");
        }
    }

    /**
     * Cleans up any clues that were retrieved by the player during the minigame, removing them from the player's inventory.
     * This is called when the minigame times out to ensure that the player does not retain any clues when the game is canceled
     */
    private void cleanRetrievedClues() {
        Arrays.stream(player.getInventory().getContents())
                .filter(Objects::nonNull)
                .forEach(item -> {
                    var pdc = item.getPersistentDataContainer();

                    if(pdc.has(HomelandSecurityNamespacedKey.CLUE.getKey())){
                        var investigationUUIDString = pdc.get(HomelandSecurityNamespacedKey.INVESTIGATION.getKey(), PersistentDataType.STRING);

                        if(investigationUUIDString != null){

                            var investigationUUID = UUID.fromString(investigationUUIDString);

                            if(investigationUUID.equals(investigation.getUniqueIdentifier())){
                                player.getInventory().remove(item);
                            }

                        }
                    }
                });
    }

    @Override
    public void onCancel() {
        // A canceled run must leave the world and the inventory as if it never started - but the
        // investigation status stays untouched, so the detective can play the search again.
        cleanRetrievedClues();
        crimeScene.deactivateBrushables();
        crimeScene.hideBorders(player);
    }

    @Override
    protected void cleanup() {
        super.cleanup();
        crimeScene.hideBorders(player);
        plugin.getPerformanceModeManager().clearCorpseFocus(player);
    }

    @Override
    protected @NotNull Map<String, String> getActionBarPlaceholders() {
        Map<String, String> placeholders = super.getActionBarPlaceholders();
        placeholders.put("%collected%", String.valueOf(getCompletedEntityCount()));
        placeholders.put("%total%", String.valueOf(getTrackedEntityCount()));
        placeholders.put("%remaining%", String.valueOf(getRemainingEntityCount()));
        return placeholders;
    }

    /**
     * Sends one of the configured minigame lines to the player.
     * <p>
     * Through {@link MiniMessageUtil} rather than MiniMessage directly, for two reasons: the
     * template's {@code <prefix>} resolves, so a minigame line carries the same identity as every
     * other line the plugin sends, and the placeholder values are bound as literal text instead of
     * being substituted into the template and parsed as markup.
     */
    private void sendConfigMessage(@Nullable String message) {
        if (message == null || message.isEmpty()) return;

        player.sendMessage(MiniMessageUtil.parseOrPlain(message, getActionBarPlaceholders()));
    }
}
