package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.HandCuffsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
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
 * cancelled flag at NORMAL: a blocked swing must leave no attack in the fight, or it would count
 * towards a case and towards its cause of death.
 */
public class CuffedAttackListener implements Listener {

    /** How long a refusal silences the next one, so held-down clicking is one message, not a stream. */
    private static final long MESSAGE_COOLDOWN_MILLIS = 2_000L;

    private final @NotNull HomelandSecurity plugin;

    /** Last refusal told to each player; entries evict on quit, and cuffs outlive sessions anyway. */
    private final @NotNull Map<UUID, Long> lastRefusalAtMillis = new ConcurrentHashMap<>();

    public CuffedAttackListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCuffedAttack(@NotNull EntityDamageByEntityEvent event) {
        Player attacker = attackingPlayer(event);
        if (attacker == null) {
            return;
        }

        // Hurting yourself is not hitting anyone: a cuffed player's own arrow falling back on them
        // is theirs to take, and cancelling it would make the cuffs a shield.
        if (attacker.getUniqueId().equals(event.getEntity().getUniqueId())) {
            return;
        }

        if (!HandCuffsImp.isCuffedNow(attacker.getUniqueId())) {
            return;
        }

        HandCuffsConfig config = handCuffsConfig();
        if (config == null || !config.isCuffedAttackBlocked()) {
            return;
        }

        event.setCancelled(true);
        tellRefused(attacker, config);
    }

    /**
     * The player behind the damage, whether they threw the punch or the projectile, or null when
     * nobody did.
     */
    private static @Nullable Player attackingPlayer(@NotNull EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    private void tellRefused(@NotNull Player attacker, @NotNull HandCuffsConfig config) {
        long now = System.currentTimeMillis();
        Long lastRefusal = lastRefusalAtMillis.get(attacker.getUniqueId());
        if (lastRefusal != null && now - lastRefusal < MESSAGE_COOLDOWN_MILLIS) {
            return;
        }
        lastRefusalAtMillis.put(attacker.getUniqueId(), now);

        Player officer = HandCuffsImp.getCuffingOfficer(attacker.getUniqueId()).orElse(null);
        Component message = config.getCuffedAttackBlockedMessage(
                Map.of("%officer_name%", officer != null ? officer.getName() : "the officer"));
        attacker.sendMessage(message != null ? message
                : Component.text("You cannot fight while cuffed.", NamedTextColor.RED));
    }

    /**
     * The live handcuffs config, read per hit because a reload replaces it. Null while it is still
     * loading: the same fail-open stance the other config gates take - a booting server refuses
     * nothing it cannot yet justify.
     */
    private @Nullable HandCuffsConfig handCuffsConfig() {
        try {
            return plugin.getHandCuffsConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        lastRefusalAtMillis.remove(event.getPlayer().getUniqueId());
    }
}
