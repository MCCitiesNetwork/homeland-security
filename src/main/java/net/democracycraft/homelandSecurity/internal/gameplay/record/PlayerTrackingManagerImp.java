package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.PlayerTrackingManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.PlayerTrackingConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.guide.AbstractCompassGuideManager;
import net.democracycraft.homelandSecurity.internal.gameplay.guide.CompassDisplayConfig;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Default {@link PlayerTrackingManager}: the shared compass machinery pointed at a player who
 * moves - through a deliberately stale lens.
 * <p>
 * The needle never points at the live position: the target is snapshotted every configured
 * number of ticks and the compass steers by the snapshot, so a running target is always somewhat
 * ahead of their own trail. A sneaking or potion-invisible target breaks the compass - the bar
 * switches to the broken template, whose obfuscation decides which details the officer loses.
 * <p>
 * No Directions pairing on purpose, unlike the processing guide: the boss bar arrow re-anchors
 * live and would leak exactly the position the snapshot rule hides.
 */
public class PlayerTrackingManagerImp
        extends AbstractCompassGuideManager<PlayerTrackingManagerImp.TrackingSession>
        implements PlayerTrackingManager {

    /** One officer's hunt: who they follow, and the stale snapshot the needle steers by. */
    public static final class TrackingSession {
        private final @NotNull UUID targetUniqueIdentifier;
        private final @NotNull String targetName;
        private @Nullable Location snapshot;
        private long lastRefreshTick;

        private TrackingSession(@NotNull UUID targetUniqueIdentifier, @NotNull String targetName) {
            this.targetUniqueIdentifier = targetUniqueIdentifier;
            this.targetName = targetName;
        }
    }

    public PlayerTrackingManagerImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public void startTracking(@NotNull Player officer, @NotNull UUID targetUniqueIdentifier, @NotNull String targetName) {
        Objects.requireNonNull(targetUniqueIdentifier, "targetUniqueIdentifier");

        // Nobody hunts themselves. Leaves any existing session alone: a self-track is a no-op, not
        // a way to drop the compass off the player an officer is actually following.
        if (officer.getUniqueId().equals(targetUniqueIdentifier)) {
            return;
        }

        putSession(officer.getUniqueId(), new TrackingSession(targetUniqueIdentifier, targetName));
    }

    @Override
    public boolean stopTracking(@NotNull UUID officerUniqueIdentifier) {
        return endSession(officerUniqueIdentifier);
    }

    @Override
    public boolean isTracking(@NotNull UUID officerUniqueIdentifier) {
        return hasSession(officerUniqueIdentifier);
    }

    @Override
    public @Nullable UUID getTrackedTarget(@NotNull UUID officerUniqueIdentifier) {
        TrackingSession session = getSession(officerUniqueIdentifier);
        return session != null ? session.targetUniqueIdentifier : null;
    }

    @Override
    protected @Nullable CompassDisplayConfig displayConfig() {
        return trackingConfig();
    }

    @Override
    protected @Nullable Location currentTarget(@NotNull Player officer, @NotNull TrackingSession session) {
        Player target = plugin.getServer().getPlayer(session.targetUniqueIdentifier);
        if (target == null || !target.isOnline()) {
            // Returning null ends the session; the officer learns why before their bar clears.
            Messages.send(officer, MessageKeys.TRACKING_TARGET_LOST, Messages.value("player", session.targetName));
            return null;
        }

        PlayerTrackingConfig config = trackingConfig();
        long refreshTicks = config == null ? 0L : config.getTargetRefreshTicks();

        // The stale lens: the snapshot only moves every refreshTicks, never in between.
        if (session.snapshot == null || elapsedTicks() - session.lastRefreshTick >= refreshTicks) {
            session.snapshot = target.getLocation();
            session.lastRefreshTick = elapsedTicks();
        }
        return session.snapshot;
    }

    @Override
    protected boolean shouldStop(@NotNull Player officer, @NotNull TrackingSession session, @NotNull Location target) {
        // A hunt has no arrival: it ends by hand, or when the target vanishes.
        return false;
    }

    @Override
    protected void render(
            @NotNull Player officer,
            @NotNull TrackingSession session,
            @NotNull Location target,
            @NotNull Map<String, String> basePlaceholders
    ) {
        PlayerTrackingConfig config = trackingConfig();
        if (config == null) {
            return;
        }

        basePlaceholders.put("%target_name%", session.targetName);

        Component bar = isCompassBroken(session)
                ? config.getBrokenActionBar(basePlaceholders)
                : config.getActionBar(basePlaceholders);
        if (bar != null) {
            officer.sendActionBar(bar);
        }
    }

    /**
     * A target in another world is the broken compass at its most literal: the session survives -
     * they may come back - but the needle has nothing true to say, so the broken template renders
     * with whatever the last snapshot yields.
     */
    @Override
    protected void onTargetWorldMismatch(@NotNull Player officer, @NotNull TrackingSession session) {
        PlayerTrackingConfig config = trackingConfig();
        if (config == null || session.snapshot == null) {
            return;
        }

        Map<String, String> placeholders = buildCompassPlaceholders(config, officer.getLocation(), session.snapshot);
        placeholders.put("%target_name%", session.targetName);

        Component bar = config.getBrokenActionBar(placeholders);
        if (bar != null) {
            officer.sendActionBar(bar);
        }
    }

    /**
     * Whether the target is currently evading: sneaking or under potion invisibility. Checked
     * against the live player on purpose - evasion works immediately, even while the position
     * snapshot stays stale.
     */
    private boolean isCompassBroken(@NotNull TrackingSession session) {
        Player target = plugin.getServer().getPlayer(session.targetUniqueIdentifier);
        return target != null
                && (target.isSneaking() || target.hasPotionEffect(PotionEffectType.INVISIBILITY));
    }

    private @Nullable PlayerTrackingConfig trackingConfig() {
        try {
            return plugin.getPlayerTrackingConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
