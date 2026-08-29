package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.HandCuffsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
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
public class HandcuffEscapeListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    /** Last attempt per player; entries evict on quit, and cuffs outlive sessions anyway. */
    private final @NotNull Map<UUID, Long> lastAttemptAtMillis = new ConcurrentHashMap<>();

    public HandcuffEscapeListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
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

        HandCuffsImp handCuffs = handCuffsTool();
        if (handCuffs == null) {
            return; // tools rebuilding mid-reload: try again on the next sneak
        }
        HandCuffsConfig config = handCuffs.getHandCuffsConfig();

        long cooldownMillis = TimeUnit.SECONDS.toMillis(Math.max(0, config.getAttemptEscapeCooldownSeconds()));
        long now = System.currentTimeMillis();
        long lastAttempt = lastAttemptAtMillis.getOrDefault(cuffed.getUniqueId(), 0L);

        if (now - lastAttempt < cooldownMillis) {
            long remainingMillis = cooldownMillis - (now - lastAttempt);
            Component cooldownMessage = config.getEscapeCooldownMessage(
                    Map.of("%remaining_time%", DurationUtil.format(remainingMillis)));
            cuffed.sendMessage(cooldownMessage != null ? cooldownMessage
                    : Component.text("You can try to slip the cuffs again in "
                            + DurationUtil.format(remainingMillis) + ".", NamedTextColor.YELLOW));
            return;
        }
        lastAttemptAtMillis.put(cuffed.getUniqueId(), now);

        int chance = config.getEscapeProbabilityPercent();
        if (ThreadLocalRandom.current().nextInt(100) < chance) {
            succeed(cuffed, handCuffs, config);
        } else {
            Component failMessage = config.getEscapeFailMessage(Map.of("%chance%", String.valueOf(chance)));
            cuffed.sendMessage(failMessage != null ? failMessage
                    : Component.text("You struggle against the cuffs, but they hold.", NamedTextColor.RED));
        }
    }

    private void succeed(@NotNull Player cuffed, @NotNull HandCuffsImp handCuffs, @NotNull HandCuffsConfig config) {
        // The officer is read before the escape clears the cuff state, or there is nobody to alert.
        Player officer = HandCuffsImp.getCuffingOfficer(cuffed.getUniqueId()).orElse(null);

        handCuffs.escapeCuffs(cuffed);

        Component successMessage = config.getEscapeSuccessMessage(
                Map.of("%officer_name%", officer != null ? officer.getName() : "the officer"));
        cuffed.sendMessage(successMessage != null ? successMessage
                : Component.text("You slipped out of the cuffs!", NamedTextColor.GREEN));

        if (officer != null && officer.isOnline()) {
            Component alert = config.getEscapeOfficerAlertMessage(Map.of("%prisoner_name%", cuffed.getName()));
            officer.sendMessage(alert != null ? alert
                    : Component.text(cuffed.getName() + " broke out of your handcuffs!", NamedTextColor.RED));
        }
    }

    /**
     * The live handcuffs tool, off the registry: tools are rebuilt on every reload, so nothing may
     * hold onto an instance across attempts.
     */
    private @Nullable HandCuffsImp handCuffsTool() {
        for (Tool<?> tool : plugin.getToolRegistry().getToolsByEventClass(PlayerInteractAtEntityEvent.class)) {
            if (tool instanceof HandCuffsImp handCuffs) {
                return handCuffs;
            }
        }
        return null;
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        lastAttemptAtMillis.remove(event.getPlayer().getUniqueId());
    }
}
