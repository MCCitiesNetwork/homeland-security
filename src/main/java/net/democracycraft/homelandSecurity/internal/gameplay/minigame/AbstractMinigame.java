package net.democracycraft.homelandSecurity.internal.gameplay.minigame;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.TimedMinigame;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.TitledMinigame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Abstract base implementation for timed minigames.
 * <p>
 * Provides common functionality like timer management, ActionBar display with placeholders, and state handling.
 */
public abstract class AbstractMinigame implements TimedMinigame, TitledMinigame {

    protected final HomelandSecurity plugin;
    protected final UUID uniqueIdentifier;
    protected final Player player;
    protected final int totalDurationSeconds;

    protected MinigameState state;
    protected int remainingTimeSeconds;
    protected BukkitTask minigameTask;
    protected long pausedAt;
    protected long startedAt;

    // Announcement system
    protected String currentAnnouncement;
    protected long announcementExpireTime;
    protected BukkitTask announcementTask;

    protected AbstractMinigame(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            int durationSeconds
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.player = Objects.requireNonNull(player, "player");
        this.totalDurationSeconds = durationSeconds;
        this.uniqueIdentifier = UUID.randomUUID();
        this.state = MinigameState.PENDING;
        this.remainingTimeSeconds = totalDurationSeconds;
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull Player getPlayer() {
        return player;
    }

    @Override
    public @NotNull MinigameState getState() {
        return state;
    }

    @Override
    public int getRemainingTimeSeconds() {
        return remainingTimeSeconds;
    }

    @Override
    public int getTotalDurationSeconds() {
        return totalDurationSeconds;
    }

    @Override
    public @NotNull String getFormattedTime() {
        return formatTime(remainingTimeSeconds);
    }

    @Override
    public int getProgressPercentage() {
        if (totalDurationSeconds <= 0) return 100;
        int elapsed = totalDurationSeconds - remainingTimeSeconds;
        return Math.min(100, (elapsed * 100) / totalDurationSeconds);
    }

    @Override
    public void addTime(int seconds) {
        remainingTimeSeconds = Math.max(0, remainingTimeSeconds + seconds);
    }

    @Override
    public void setRemainingTime(int seconds) {
        remainingTimeSeconds = Math.max(0, seconds);
    }

    @Override
    public @NotNull String getFormattedActionBar() {
        String format = state == MinigameState.PAUSED
                ? getActionbarPausedFormat()
                : getActionbarFormat();

        Map<String, String> placeholders = getActionBarPlaceholders();

        // Add announcement placeholder
        String announcement = getActiveAnnouncement();
        placeholders.put("%announcement%", announcement != null ? announcement : "");

        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            format = format.replace(entry.getKey(), entry.getValue());
        }
        return format;
    }

    /**
     * Gets the currently active announcement, or null if none is active.
     *
     * @return the current announcement text, or null
     */
    protected String getActiveAnnouncement() {
        if (currentAnnouncement != null && System.currentTimeMillis() < announcementExpireTime) {
            return currentAnnouncement;
        }
        currentAnnouncement = null;
        return null;
    }

    /**
     * Shows a temporary announcement in the ActionBar.
     * The announcement will be displayed alongside the timer for the specified duration.
     *
     * @param message       the announcement message (MiniMessage format supported in final display)
     * @param durationTicks how long to show the announcement in ticks (20 ticks = 1 second)
     */
    public void showAnnouncement(@NotNull String message, int durationTicks) {
        Objects.requireNonNull(message, "message");

        this.currentAnnouncement = message;
        this.announcementExpireTime = System.currentTimeMillis() + (durationTicks * 50L);

        // Cancel existing announcement task if any
        if (announcementTask != null) {
            announcementTask.cancel();
        }

        // Schedule task to clear announcement and update display
        announcementTask = new BukkitRunnable() {
            @Override
            public void run() {
                currentAnnouncement = null;
                updateDisplay();
            }
        }.runTaskLater(plugin, durationTicks);

        // Immediately update display to show the announcement
        updateDisplay();
    }

    /**
     * Shows a temporary announcement for a default duration of 3 seconds.
     *
     * @param message the announcement message
     */
    public void showAnnouncement(@NotNull String message) {
        showAnnouncement(message, 60); // 3 seconds default
    }

    /**
     * Clears the current announcement immediately.
     */
    public void clearAnnouncement() {
        currentAnnouncement = null;
        if (announcementTask != null) {
            announcementTask.cancel();
            announcementTask = null;
        }
        updateDisplay();
    }

    /**
     * Gets the ActionBar format string. Subclasses should override.
     */
    protected abstract @NotNull String getActionbarFormat();

    /**
     * Gets the ActionBar format string when paused. Subclasses should override.
     */
    protected abstract @NotNull String getActionbarPausedFormat();

    /**
     * Gets whether the ActionBar should be shown. Subclasses should override.
     */
    protected abstract boolean isShowActionbar();

    /**
     * Gets the title MiniMessage format string. Subclasses should override.
     *
     * @return the title in MiniMessage format
     */
    protected abstract @NotNull String getTitleMiniMessage();

    /**
     * Gets the subtitle MiniMessage format string. Subclasses should override.
     *
     * @return the subtitle in MiniMessage format, or null for no subtitle
     */
    protected abstract @NotNull String getSubtitleMiniMessage();

    /**
     * Gets the title fade in duration in ticks. Subclasses should override.
     *
     * @return fade in duration in ticks
     */
    protected abstract int getTitleFadeInTicks();

    /**
     * Gets the title stay duration in ticks. Subclasses should override.
     *
     * @return stay duration in ticks
     */
    protected abstract int getTitleStayTicks();

    /**
     * Gets the title fade out duration in ticks. Subclasses should override.
     *
     * @return fade out duration in ticks
     */
    protected abstract int getTitleFadeOutTicks();

    @Override
    public @NotNull Component getTitle() {
        String titleFormat = getTitleMiniMessage();
        if (titleFormat.isEmpty()) {
            return Component.text(getClass().getSimpleName(), NamedTextColor.GOLD);
        }

        Map<String, String> placeholders = getTitlePlaceholders();
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            titleFormat = titleFormat.replace(entry.getKey(), entry.getValue());
        }
        return MiniMessage.miniMessage().deserialize(titleFormat);
    }

    /**
     * Gets the subtitle component for this minigame.
     *
     * @return the subtitle component, or empty if no subtitle configured
     */
    public @NotNull Component getSubtitle() {
        String subtitleFormat = getSubtitleMiniMessage();
        if (subtitleFormat.isEmpty()) {
            return Component.empty();
        }

        Map<String, String> placeholders = getTitlePlaceholders();
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            subtitleFormat = subtitleFormat.replace(entry.getKey(), entry.getValue());
        }
        return MiniMessage.miniMessage().deserialize(subtitleFormat);
    }

    /**
     * Gets the placeholders for title formatting.
     * Subclasses can override to add additional placeholders.
     *
     * @return map of placeholder keys to values
     */
    protected @NotNull Map<String, String> getTitlePlaceholders() {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", player.getName());
        placeholders.put("%minigame_type%", getClass().getSimpleName());
        return placeholders;
    }

    /**
     * Gets the placeholders for ActionBar formatting.
     * Subclasses should override to add additional placeholders.
     *
     * @return map of placeholder keys to values
     */
    protected @NotNull Map<String, String> getActionBarPlaceholders() {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%time%", formatTime(remainingTimeSeconds));
        placeholders.put("%time_seconds%", String.valueOf(remainingTimeSeconds));
        placeholders.put("%total_time%", formatTime(totalDurationSeconds));
        placeholders.put("%progress%", String.valueOf(getProgressPercentage()));
        return placeholders;
    }

    @Override
    public void start() {
        if (state != MinigameState.PENDING) {
            return;
        }

        state = MinigameState.RUNNING;
        startedAt = System.currentTimeMillis();

        // Register with manager
        plugin.getMinigameManager().registerMinigame(this);

        // Show title to player
        showTitle();

        // Start the timer
        startTimer();

        // Initial display update
        updateDisplay();

        // Call implementation-specific start
        onStart();
    }

    /**
     * Shows the minigame title to the player.
     * Can be overridden by subclasses for custom title display.
     */
    protected void showTitle() {
        Component title = getTitle();
        Component subtitle = getSubtitle();

        int fadeInTicks = getTitleFadeInTicks();
        int stayTicks = getTitleStayTicks();
        int fadeOutTicks = getTitleFadeOutTicks();

        // Use defaults if not configured
        if (fadeInTicks <= 0) fadeInTicks = 10; // 0.5 seconds
        if (stayTicks <= 0) stayTicks = 40; // 2 seconds
        if (fadeOutTicks <= 0) fadeOutTicks = 10; // 0.5 seconds

        player.showTitle(Title.title(
                title,
                subtitle,
                Title.Times.times(
                        Duration.ofMillis(fadeInTicks * 50L),
                        Duration.ofMillis(stayTicks * 50L),
                        Duration.ofMillis(fadeOutTicks * 50L)
                )
        ));
    }

    /**
     * Called when the minigame starts. Override to add custom start logic.
     */
    protected void onStart() {
        // Override in subclasses
    }

    @Override
    public void pause() {
        if (state != MinigameState.RUNNING) {
            return;
        }

        state = MinigameState.PAUSED;
        pausedAt = System.currentTimeMillis();

        if (minigameTask != null) {
            minigameTask.cancel();
            minigameTask = null;
        }

        updateDisplay();
        onPause();
    }

    /**
     * Called when the minigame is paused. Override to add custom pause logic.
     */
    protected void onPause() {
        // Override in subclasses
    }

    @Override
    public void resume() {
        if (state != MinigameState.PAUSED) {
            return;
        }

        state = MinigameState.RUNNING;

        // Start the timer again
        startTimer();

        updateDisplay();
        onResume();
    }

    /**
     * Called when the minigame is resumed. Override to add custom resume logic.
     */
    protected void onResume() {
        // Override in subclasses
    }

    @Override
    public void cancel() {
        if (state == MinigameState.COMPLETED || state == MinigameState.CANCELLED ||
            state == MinigameState.FORCED_WIN || state == MinigameState.FORCED_LOSS) {
            return;
        }

        state = MinigameState.CANCELLED;
        cleanup();
        onCancel();
    }

    /**
     * Called when the minigame is canceled. Override to add custom cancellation logic.
     */
    public abstract void onCancel();

    @Override
    public void forceWin() {
        if (!isActive()) {
            return;
        }

        state = MinigameState.FORCED_WIN;
        cleanup();

        Messages.send(player, MessageKeys.MINIGAME_FORCE_WON);
        onComplete();
    }

    @Override
    public void forceLoss() {
        if (!isActive()) {
            return;
        }

        state = MinigameState.FORCED_LOSS;
        cleanup();

        Messages.send(player, MessageKeys.MINIGAME_FORCE_LOST);
        onTimeout();
    }

    @Override
    public void onComplete() {
        if (state != MinigameState.FORCED_WIN) {
            state = MinigameState.COMPLETED;
        }
        cleanup();
    }

    @Override
    public void onTimeout() {
        if (state != MinigameState.FORCED_LOSS) {
            state = MinigameState.TIMED_OUT;
        }
        cleanup();
    }

    /**
     * Checks if the minigame is currently active (running or paused).
     */
    protected boolean isActive() {
        return state == MinigameState.RUNNING || state == MinigameState.PAUSED;
    }

    /**
     * Cleans up resources when the minigame ends.
     */
    protected void cleanup() {
        if (minigameTask != null) {
            minigameTask.cancel();
            minigameTask = null;
        }

        if (announcementTask != null) {
            announcementTask.cancel();
            announcementTask = null;
        }

        // Clear action bar
        player.sendActionBar(Component.empty());

        // Unregister from manager
        plugin.getMinigameManager().unregisterMinigame(this);
    }

    /**
     * Starts the countdown timer.
     */
    protected void startTimer() {
        minigameTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (state != MinigameState.RUNNING) {
                    cancel();
                    return;
                }

                remainingTimeSeconds--;
                updateDisplay();

                if (remainingTimeSeconds <= 0) {
                    cancel();
                    onTimeout();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    @Override
    public void updateDisplay() {
        if (!player.isOnline() || !isShowActionbar()) {
            return;
        }

        Component actionBar = MiniMessage.miniMessage().deserialize(getFormattedActionBar());
        player.sendActionBar(actionBar);
    }

    /**
     * Formats seconds into MM:SS format.
     */
    protected String formatTime(int seconds) {
        int minutes = seconds / 60;
        int secs = seconds % 60;
        return String.format("%02d:%02d", minutes, secs);
    }
}
