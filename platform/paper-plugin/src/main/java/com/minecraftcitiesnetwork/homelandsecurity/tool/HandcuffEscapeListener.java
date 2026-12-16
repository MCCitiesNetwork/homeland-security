package com.minecraftcitiesnetwork.homelandsecurity.tool;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * The cuffed player's way out: sneaking rolls an escape attempt against the configured chance,
 * throttled by the configured cooldown so holding shift is one attempt, not a stream of them.
 * <p>
 * A successful roll frees them through {@link HandCuffsImp#escapeCuffs} - same cleanup as an
 * uncuff, removal reason {@code ESCAPED} - and tells the officer they lost their prisoner. A failed
 * roll costs the cooldown and nothing else. Attempts are personal: only the start of a sneak
 * counts, releases are ignored.
 */
public final class HandcuffEscapeListener implements Listener {

    private final @NotNull Supplier<ToolRegistry> toolRegistry;

    /** Last attempt per player; entries evict on quit, and cuffs outlive sessions anyway. */
    private final @NotNull Map<UUID, Long> lastAttemptAtMillis = new ConcurrentHashMap<>();

    public HandcuffEscapeListener(@NotNull Supplier<ToolRegistry> toolRegistry) {
        this.toolRegistry = toolRegistry;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneakAttempt(@NotNull PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            return; // releasing shift is not an attempt
        }

        Player cuffed = event.getPlayer();
        if (!HandCuffsImp.isCuffedNow(cuffed.getUniqueId())) {
            return;
        }

        Optional<HandCuffsImp> liveTool = handCuffsTool();
        if (liveTool.isEmpty()) {
            return; // tools rebuilding mid-reload: try again on the next sneak
        }
        HandCuffsImp handCuffs = liveTool.orElseThrow();
        HandCuffsConfig config = handCuffs.handCuffsConfig();

        long cooldownMillis = TimeUnit.SECONDS.toMillis(Math.max(0, config.attemptEscapeCooldownSeconds()));
        long now = System.currentTimeMillis();
        long lastAttempt = lastAttemptAtMillis.getOrDefault(cuffed.getUniqueId(), 0L);

        if (now - lastAttempt < cooldownMillis) {
            String remaining = DurationUtil.format(cooldownMillis - (now - lastAttempt));
            cuffed.sendMessage(config.getEscapeCooldownMessage(Map.of("%remaining_time%", remaining)).orElseGet(() ->
                    Messages.of(MessageKeys.TOOL_CUFF_ESCAPE_COOLDOWN, Messages.value("remaining", remaining))));
            return;
        }
        lastAttemptAtMillis.put(cuffed.getUniqueId(), now);

        int chance = config.escapeProbabilityPercent();
        if (ThreadLocalRandom.current().nextInt(100) < chance) {
            succeed(cuffed, handCuffs, config);
        } else {
            cuffed.sendMessage(config.getEscapeFailMessage(Map.of("%chance%", String.valueOf(chance))).orElseGet(() ->
                    Messages.of(MessageKeys.TOOL_CUFF_ESCAPE_FAILED)));
        }
    }

    private void succeed(@NotNull Player cuffed, @NotNull HandCuffsImp handCuffs, @NotNull HandCuffsConfig config) {
        // The officer is read before the escape clears the cuff state, or there is nobody to alert.
        Optional<Player> officer = HandCuffsImp.getCuffingOfficer(cuffed.getUniqueId());

        handCuffs.escapeCuffs(cuffed);

        cuffed.sendMessage(config.getEscapeSuccessMessage(
                Map.of("%officer_name%", officer.map(Player::getName).orElse("the officer"))).orElseGet(() ->
                Messages.of(MessageKeys.TOOL_CUFF_ESCAPE_SUCCEEDED)));

        if (officer.isPresent() && officer.orElseThrow().isOnline()) {
            officer.orElseThrow().sendMessage(config.getEscapeOfficerAlertMessage(Map.of("%prisoner_name%", cuffed.getName()))
                    .orElseGet(() -> Messages.of(MessageKeys.TOOL_CUFF_ESCAPE_OFFICER_ALERT,
                            Messages.value("prisoner", cuffed.getName()))));
        }
    }

    /**
     * The live handcuffs tool, off the registry: tools are rebuilt on every reload, so nothing may
     * hold onto an instance across attempts.
     */
    private @NotNull Optional<HandCuffsImp> handCuffsTool() {
        for (Tool<?> tool : toolRegistry.get().getToolsByEventClass(PlayerInteractAtEntityEvent.class)) {
            if (tool instanceof HandCuffsImp handCuffs) {
                return Optional.of(handCuffs);
            }
        }
        return Optional.empty();
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        lastAttemptAtMillis.remove(event.getPlayer().getUniqueId());
    }
}
