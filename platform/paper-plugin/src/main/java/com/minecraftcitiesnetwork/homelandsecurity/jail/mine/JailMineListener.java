package com.minecraftcitiesnetwork.homelandsecurity.jail.mine;

import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailMineBlockBreakEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalLong;

/**
 * Awards sentence reductions for mining configured blocks inside a jail mine.
 * <p>
 * Consumes {@link JailMineBlockBreakEvent} (fired by {@code RegionListener}) rather than the raw
 * Bukkit break, so external plugins can observe or cancel mine breaks independently. The breaker
 * must be serving a sentence — a non-prisoner mining here (WorldGuard permitting) triggers nothing.
 * Protection and block regeneration are not handled here: WorldGuard and the server own those.
 */
public final class JailMineListener implements Listener {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<JailingManager> jailingManagerSupplier;
    private final @NotNull Supplier<JailNotificationService> jailNotificationService;
    private final @NotNull Supplier<JailMineConfig> jailMineConfig;

    public JailMineListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<JailingManager> jailingManagerSupplier,
            @NotNull Supplier<JailNotificationService> jailNotificationService, @NotNull Supplier<JailMineConfig> jailMineConfig) {
        this.plugin = plugin;
        this.logger = logger;
        this.jailingManagerSupplier = jailingManagerSupplier;
        this.jailNotificationService = jailNotificationService;
        this.jailMineConfig = jailMineConfig;
    }

    @EventHandler(ignoreCancelled = true)
    public void onJailMineBlockBreak(@NotNull JailMineBlockBreakEvent event) {
        Optional<JailMineConfig> operational = jailMineConfig().filter(JailMineConfig::isOperational);
        if (operational.isEmpty()) {
            return; // unloaded or misconfigured (mismatched lists) — the mine awards nothing
        }
        JailMineConfig config = operational.orElseThrow();

        Player miner = event.player();
        JailingManager jailingManager = jailingManagerSupplier.get();

        // Only prisoners earn reductions; anyone else mining here is not our concern.
        if (jailingManager.getRemainingSentenceMs(miner.getUniqueId()).orElse(0L) <= 0L) {
            return;
        }

        // A fugitive who sneaks back into the mine earns nothing: their clock is paused, and so
        // are their credits, until recapture.
        if (jailingManager.fugitiveManager().isFugitive(miner)) {
            return;
        }

        // Credits require an actively serving clock. This also closes the relog window where the
        // fugitive flag has not been restored from the database yet (the row is still paused).
        boolean serving = jailingManager.getActiveSentence(miner.getUniqueId())
                .map(row -> row.serving())
                .orElse(false);
        if (!serving) {
            return;
        }

        Material blockType = event.block().getType();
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
                    jailNotificationService.get().notifySentenceReduced(miner, creditMs, remainingMs, blockType);
                }))
                .exceptionally(throwable -> {
                    StyledLog.warn(logger, "JailMine",
                            "Failed to credit " + miner.getName() + " for mining " + blockType.name(), throwable);
                    return null;
                });
    }

    private @NotNull Optional<JailMineConfig> jailMineConfig() {
        try {
            return Optional.of(jailMineConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
