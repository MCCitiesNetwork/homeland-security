package net.democracycraft.homelandSecurity.internal.gameplay.engine.target;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Resolves the case a player is reporting when they dial {@code /911} over their own body.
 * <p>
 * The other half of {@link CorpseTargetResolver}: that one answers "whose body am I looking at",
 * this one answers "was I the one who just died". A victim cannot report from the death screen -
 * the client refuses chat there - so the window is measured from the respawn, not from the death.
 * <p>
 * The case is remembered as {@link #caseOpened(UUID, UUID) the death listener opens it} rather than
 * searched for afterwards, because an investigation's own {@code createdAt} is not comparable to
 * wall-clock time.
 * <p>
 * State is session-scoped: a player who quits from the death screen and comes back has forfeited
 * the window, which at two minutes is very nearly expired anyway.
 */
public final class OwnDeathTargetResolver implements Listener {

    /** A death that has not been respawned from yet, so the window has not started. */
    private static final long NOT_RESPAWNED = -1L;

    private final @NotNull HomelandSecurity plugin;

    private final Map<UUID, PendingDeath> pendingDeaths = new ConcurrentHashMap<>();

    public OwnDeathTargetResolver(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Records the case opened for a player's death, so the victim can report it without a body in
     * view.
     * <p>
     * Ignored when no death of that player is pending: the case belongs to a death this resolver
     * never saw (a pet's, or one from before the plugin loaded), and there is no window to attach
     * it to.
     *
     * @param victimUniqueIdentifier the player who died
     * @param investigationId        the case opened for the death
     */
    public void caseOpened(@NotNull UUID victimUniqueIdentifier, @NotNull UUID investigationId) {
        pendingDeaths.computeIfPresent(victimUniqueIdentifier,
                (_, pending) -> new PendingDeath(investigationId, pending.respawnedAtMillis()));
    }

    /**
     * Finds the case this player may report on the strength of having been its victim.
     *
     * @param player the player running {@code /911}
     * @return the case, or empty when they have no reportable death of their own in the window
     */
    public @NotNull Optional<Investigation<?, ?>> resolve(@NotNull Player player) {
        Objects.requireNonNull(player, "player");

        PendingDeath pending = pendingDeaths.get(player.getUniqueId());
        if (pending == null || !pending.isWindowOpen(windowMillis())) {
            return Optional.empty();
        }
        return reportableCase(pending);
    }

    /**
     * Whether this player had a death of their own to report and left it too long.
     * <p>
     * Only for choosing which refusal to send: "the window closed" reads very differently from "no
     * body in view" to somebody who was told to run the command in the first place.
     *
     * @param player the player running {@code /911}
     * @return true when a case of theirs is still unreported but the window has passed
     */
    public boolean hasMissedWindow(@NotNull Player player) {
        Objects.requireNonNull(player, "player");

        PendingDeath pending = pendingDeaths.get(player.getUniqueId());
        return pending != null
                && !pending.isWindowOpen(windowMillis())
                && reportableCase(pending).isPresent();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(@NotNull PlayerDeathEvent event) {
        // Overwrites rather than merges: dying again abandons the previous death's window, and the
        // case that death opened is somebody else's to find now.
        pendingDeaths.put(event.getEntity().getUniqueId(), new PendingDeath(null, NOT_RESPAWNED));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(@NotNull PlayerRespawnEvent event) {
        // computeIfPresent, so only a death this resolver saw starts a window. The case may not be
        // attached yet - it is built asynchronously - and arrives later through caseOpened.
        pendingDeaths.computeIfPresent(event.getPlayer().getUniqueId(),
                (_, pending) -> new PendingDeath(pending.investigationId(), System.currentTimeMillis()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        pendingDeaths.remove(event.getPlayer().getUniqueId());
    }

    /**
     * The case behind a pending death, if it is still there to be reported.
     * <p>
     * Re-read from the manager on every call: the body may have been found and the case reported,
     * claimed or closed since the death, and reporting it again is exactly what the status rules in
     * {@code EmergencyManager} exist to refuse.
     */
    private @NotNull Optional<Investigation<?, ?>> reportableCase(@NotNull PendingDeath pending) {
        UUID investigationId = pending.investigationId();
        if (investigationId == null) {
            return Optional.empty();
        }

        Investigation<?, ?> investigation = plugin.getInvestigationManager().getInvestigation(investigationId);
        if (investigation == null || investigation.getStatus() != InvestigationStatus.NOT_REPORTED) {
            return Optional.empty();
        }
        return Optional.of(investigation);
    }

    private long windowMillis() {
        return TimeUnit.SECONDS.toMillis(plugin.getEmergencyTargetingConfig().getSelfReportWindowSeconds());
    }

    /**
     * A death waiting to be reported by the player it happened to.
     *
     * @param investigationId   the case opened for it, null until the death listener has built it
     * @param respawnedAtMillis when the player respawned, {@link #NOT_RESPAWNED} while they have not
     */
    private record PendingDeath(@Nullable UUID investigationId, long respawnedAtMillis) {

        boolean isWindowOpen(long windowMillis) {
            return respawnedAtMillis != NOT_RESPAWNED
                    && System.currentTimeMillis() - respawnedAtMillis <= windowMillis;
        }
    }
}
