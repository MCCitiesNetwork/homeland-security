package com.minecraftcitiesnetwork.homelandsecurity.tool;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Refuses the attacks of a cuffed player, while {@code cuffed-attacks-allowed} stays off.
 * <p>
 * Both hands: a swing, and a projectile they put in the air - the arrow is judged by who shot it,
 * so a bow drawn before the cuffs went on still lands on a refusal. Damage they <em>take</em> is
 * untouched; only what they deal is.
 * <p>
 * Runs at {@link EventPriority#LOW} so the refusal precedes the fight recorder, which reads the
 * cancelled flag at MONITOR: a blocked swing must leave no attack in the fight, or it would count
 * towards a case and towards its cause of death.
 */
public final class CuffedAttackListener implements Listener {

    /** How long a refusal silences the next one, so held-down clicking is one message, not a stream. */
    private static final long MESSAGE_COOLDOWN_MILLIS = 2_000L;

    private final @NotNull Supplier<HandCuffsConfig> handCuffsConfig;

    /** Last refusal told to each player; entries evict on quit, and cuffs outlive sessions anyway. */
    private final @NotNull Map<UUID, Long> lastRefusalAtMillis = new ConcurrentHashMap<>();

    public CuffedAttackListener(@NotNull Supplier<HandCuffsConfig> handCuffsConfig) {
        this.handCuffsConfig = handCuffsConfig;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCuffedAttack(@NotNull EntityDamageByEntityEvent event) {
        Optional<Player> attackingPlayer = attackingPlayer(event);
        if (attackingPlayer.isEmpty()) {
            return;
        }
        Player attacker = attackingPlayer.orElseThrow();

        // Hurting yourself is not hitting anyone: a cuffed player's own arrow falling back on them
        // is theirs to take, and cancelling it would make the cuffs a shield.
        if (attacker.getUniqueId().equals(event.getEntity().getUniqueId())) {
            return;
        }

        if (!HandCuffsImp.isCuffedNow(attacker.getUniqueId())) {
            return;
        }

        Optional<HandCuffsConfig> loaded = handCuffsConfig();
        if (loaded.isEmpty()) {
            return;
        }
        HandCuffsConfig config = loaded.orElseThrow();
        if (!config.isCuffedAttackBlocked()) {
            return;
        }

        event.setCancelled(true);
        tellRefused(attacker, config);
    }

    /**
     * The player behind the damage, whether they threw the punch or the projectile, or empty when
     * nobody did.
     */
    private static @NotNull Optional<Player> attackingPlayer(@NotNull EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return Optional.of(player);
        }
        if (event.getDamager() instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return Optional.of(player);
            }
        }
        return Optional.empty();
    }

    private void tellRefused(@NotNull Player attacker, @NotNull HandCuffsConfig config) {
        long now = System.currentTimeMillis();
        Long lastRefusal = lastRefusalAtMillis.get(attacker.getUniqueId());
        if (lastRefusal != null && now - lastRefusal < MESSAGE_COOLDOWN_MILLIS) {
            return;
        }
        lastRefusalAtMillis.put(attacker.getUniqueId(), now);

        String officerName = HandCuffsImp.getCuffingOfficer(attacker.getUniqueId()).map(Player::getName).orElse("the officer");
        attacker.sendMessage(config.getCuffedAttackBlockedMessage(Map.of("%officer_name%", officerName))
                .orElseGet(() -> Messages.of(MessageKeys.TOOL_CUFFED_CANNOT_FIGHT)));
    }

    /**
     * The live handcuffs config, read per hit because a reload replaces it. Empty while it is still
     * loading: the same fail-open stance the other config gates take - a booting server refuses
     * nothing it cannot yet justify.
     */
    private @NotNull Optional<HandCuffsConfig> handCuffsConfig() {
        try {
            return Optional.of(handCuffsConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        lastRefusalAtMillis.remove(event.getPlayer().getUniqueId());
    }
}
