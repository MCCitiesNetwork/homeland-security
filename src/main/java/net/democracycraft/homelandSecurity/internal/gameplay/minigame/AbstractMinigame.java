package net.democracycraft.homelandSecurity.internal.gameplay.minigame;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.TimedMinigame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Abstract base implementation for timed minigames.
 * <p>
 * Provides common functionality like timer management, ActionBar display with placeholders, and state handling.
 */
public abstract class AbstractMinigame implements TimedMinigame {

    protected final HomelandSecurity plugin;
    protected final UUID uniqueIdentifier;
    protected final Player player;
    protected final int totalDurationSeconds;

    protected MinigameState state;
    protected int remainingTimeSeconds;
    protected BukkitTask timerTask;
    protected long pausedAt;
    protected long startedAt;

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
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            format = format.replace(entry.getKey(), entry.getValue());
        }
        return format;
    }

    /**
     * Gets the ActionBar format string. Subclasses should override.
     */
    protected abstract String getActionbarFormat();

    /**
     * Gets the ActionBar format string when paused. Subclasses should override.
     */
    protected abstract String getActionbarPausedFormat();

    /**
     * Gets whether the ActionBar should be shown. Subclasses should override.
     */
    protected abstract boolean isShowActionbar();

    /**
     * Gets the placeholders for ActionBar formatting.
     * Subclasses should override to add additional placeholders.
     *
     * @return map of placeholder keys to values
     */
    protected Map<String, String> getActionBarPlaceholders() {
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

        // Start the timer
        startTimer();

        // Initial display update
        updateDisplay();

        // Call implementation-specific start
        onStart();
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

        if (timerTask != null) {
            timerTask.cancel();
            timerTask = null;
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
     * Called when the minigame is cancelled. Override to add custom cancellation logic.
     */
    protected void onCancel() {
        // Override in subclasses
    }

    @Override
    public void forceWin() {
        if (!isActive()) {
            return;
        }

        state = MinigameState.FORCED_WIN;
        cleanup();

        player.sendMessage(Component.text("🏆 Minigame force-won by an administrator!", NamedTextColor.GOLD));
        onComplete();
    }

    @Override
    public void forceLoss() {
        if (!isActive()) {
            return;
        }

        state = MinigameState.FORCED_LOSS;
        cleanup();

        player.sendMessage(Component.text("💀 Minigame force-lost by an administrator.", NamedTextColor.RED));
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
        if (timerTask != null) {
            timerTask.cancel();
            timerTask = null;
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
        timerTask = new BukkitRunnable() {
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
