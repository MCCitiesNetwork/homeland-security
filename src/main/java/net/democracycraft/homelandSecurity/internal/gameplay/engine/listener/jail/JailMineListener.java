package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.jail.JailMineBlockBreakEvent;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.JailMineConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalLong;

/**
 * Awards sentence reductions for mining configured blocks inside a jail mine.
 * <p>
 * Consumes {@link JailMineBlockBreakEvent} (fired by {@code RegionListener}) rather than the raw
 * Bukkit break, so external plugins can observe or cancel mine breaks independently. The breaker
 * must be serving a sentence — a non-prisoner mining here (WorldGuard permitting) triggers nothing.
 * Protection and block regeneration are not handled here: WorldGuard and the server own those.
 */
public class JailMineListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public JailMineListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onJailMineBlockBreak(@NotNull JailMineBlockBreakEvent event) {
        JailMineConfig config = jailMineConfig();
        if (config == null || !config.isOperational()) {
            return; // unloaded or misconfigured (mismatched lists) — the mine awards nothing
        }

        Player miner = event.getPlayer();
        JailingManager jailingManager = plugin.getJailingManager();

        // Only prisoners earn reductions; anyone else mining here is not our concern.
        if (jailingManager.getRemainingSentenceMs(miner.getUniqueId()).orElse(0L) <= 0L) {
            return;
        }

        // A fugitive who sneaks back into the mine earns nothing: their clock is paused, and so
        // are their credits, until recapture.
        if (jailingManager.getFugitiveManager().isFugitive(miner)) {
            return;
        }

        // Credits require an actively serving clock. This also closes the relog window where the
        // fugitive flag has not been restored from the database yet (the row is still paused).
        boolean serving = jailingManager.getActiveSentence(miner.getUniqueId())
                .map(row -> Boolean.TRUE.equals(row.getServing()))
                .orElse(false);
        if (!serving) {
            return;
        }

        Material blockType = event.getBlock().getType();
        OptionalLong reduction = config.getReductionMillis(blockType);
        if (reduction.isEmpty()) {
            return; // unlisted blocks reduce nothing
        }

        long creditMs = reduction.getAsLong();
        jailingManager.reduceSentence(miner.getUniqueId(), creditMs, "jail-mine: " + blockType.name())
                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    long remainingMs = jailingManager.getRemainingSentenceMs(miner.getUniqueId()).orElse(0L);
                    if (remainingMs <= 0L) {
                        return; // the credit completed the sentence — the release notification already fired
                    }
                    plugin.getJailNotificationService().notifySentenceReduced(miner, creditMs, remainingMs, blockType);
                }))
                .exceptionally(throwable -> {
                    StyledLog.warn(plugin.getComponentLogger(), Component.text()
                            .append(Component.text("[JailMine] ", NamedTextColor.GOLD))
                            .append(Component.text("Failed to credit ", NamedTextColor.GRAY))
                            .append(Component.text(miner.getName(), NamedTextColor.YELLOW))
                            .append(Component.text(" for mining ", NamedTextColor.GRAY))
                            .append(Component.text(blockType.name(), NamedTextColor.YELLOW))
                            .append(Component.text(": " + throwable.getMessage(), NamedTextColor.RED))
                            .build());
                    return null;
                });
    }

    private @Nullable JailMineConfig jailMineConfig() {
        try {
            return plugin.getJailMineConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
