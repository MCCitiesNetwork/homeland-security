package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.guide.ProcessingGuideSettings;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager;
import com.minecraftcitiesnetwork.homelandsecurity.guide.AbstractCompassGuideManager;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Default {@link PlayerTrackingManager}: the shared compass machinery pointed at a player who
 * moves - through a deliberately stale lens.
 * <p>
 * The needle never points at the live position: the target is snapshotted every configured
 * number of ticks and the compass steers by the snapshot, so a running target is always somewhat
 * ahead of their own trail. A sneaking or potion-invisible target breaks the compass - the bar
 * switches to the broken template, in which the heading, distance and height are replaced by a fixed text.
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
        /**
         * Whether the officer was last told the track is held. The live check, {@code isOnlineTo},
         * decides whether the target is offline; this only lets the off and back lines go once.
         */
        private boolean waiting;

        private TrackingSession(@NotNull UUID targetUniqueIdentifier, @NotNull String targetName) {
            this.targetUniqueIdentifier = targetUniqueIdentifier;
            this.targetName = targetName;
        }
    }

    private final @NotNull Visibility visibility;

    public PlayerTrackingManagerImp(@NotNull Plugin plugin, @NotNull Supplier<PlayerTrackingSettings> playerTrackingConfig,
            @NotNull Supplier<ProcessingGuideSettings> processingGuideConfig, @NotNull Supplier<DirectionService> directionService,
            @NotNull Visibility visibility) {
        super(plugin, playerTrackingConfig, processingGuideConfig, directionService);
        this.visibility = Objects.requireNonNull(visibility, "visibility");
    }

    @Override
    public @NotNull StartResult canStart(@NotNull Player officer, @NotNull UUID targetUniqueIdentifier) {
        // Nobody hunts themselves.
        if (officer.getUniqueId().equals(targetUniqueIdentifier)) {
            return StartResult.SELF;
        }
        // Switched off in the file: no track starts, so nothing is hidden or drawn for one.
        if (trackingConfig().filter(PlayerTrackingSettings::enabled).isEmpty()) {
            return StartResult.SWITCHED_OFF;
        }
        // A track is held while its target is offline, but none starts on somebody already gone:
        // the officer would get a compass that has never pointed anywhere.
        if (visibility.find(officer, targetUniqueIdentifier).isEmpty()) {
            return StartResult.OFFLINE;
        }
        return StartResult.STARTED;
    }

    @Override
    public @NotNull StartResult startTracking(@NotNull Player officer, @NotNull UUID targetUniqueIdentifier, @NotNull String targetName) {
        Objects.requireNonNull(targetUniqueIdentifier, "targetUniqueIdentifier");

        // A refusal leaves any existing session alone: a self-track is a no-op, not a way to drop
        // the compass off the player an officer is actually following.
        StartResult result = canStart(officer, targetUniqueIdentifier);
        if (result == StartResult.STARTED) {
            putSession(officer.getUniqueId(), new TrackingSession(targetUniqueIdentifier, targetName));
        }
        return result;
    }

    @Override
    public boolean stopTracking(@NotNull UUID officerUniqueIdentifier) {
        return endSession(officerUniqueIdentifier);
    }

    @Override
    public boolean isTracking(@NotNull UUID officerUniqueIdentifier) {
        return hasSession(officerUniqueIdentifier);
    }

    /**
     * Read live, not off the flag the tick keeps: between a logout and the next tick the flag has
     * not caught up, and the step bar asks every second.
     */
    @Override
    public boolean isDrawing(@NotNull UUID officerUniqueIdentifier) {
        return getSession(officerUniqueIdentifier).filter(session -> isOnlineTo(officerUniqueIdentifier, session)).isPresent();
    }

    @Override
    public @NotNull Optional<UUID> getTrackedTarget(@NotNull UUID officerUniqueIdentifier) {
        return getSession(officerUniqueIdentifier).map(session -> session.targetUniqueIdentifier);
    }

    @Override
    protected @NotNull Optional<PlayerTrackingSettings> displayConfig() {
        return trackingConfig();
    }

    @Override
    protected @NotNull Optional<Location> currentTarget(@NotNull Player officer, @NotNull TrackingSession session) {
        Player target = plugin.getServer().getPlayer(session.targetUniqueIdentifier);
        if (target == null || !isOnlineTo(officer.getUniqueId(), session)) {
            // Gone between the wait check and here: nothing to point at this tick.
            return Optional.empty();
        }

        long refreshTicks = trackingConfig().map(PlayerTrackingSettings::targetRefreshTicks).orElse(0);

        // The stale lens: the snapshot only moves every refreshTicks, never in between.
        if (session.snapshot == null || elapsedTicks() - session.lastRefreshTick >= refreshTicks) {
            session.snapshot = target.getLocation();
            session.lastRefreshTick = elapsedTicks();
        }
        return Optional.ofNullable(session.snapshot);
    }

    /**
     * A track ends, once and with its line, when a reload switched tracking off or the officer has
     * lost the right to track. Asked of every track, held ones included, so a track held for a target
     * who logged out cannot outlive either: it would go on giving a suspect's bearing to somebody who
     * may no longer have it.
     */
    @Override
    protected boolean endedBeforeDrawing(@NotNull Player officer, @NotNull TrackingSession session) {
        if (trackingConfig().filter(config -> !config.enabled()).isPresent()) {
            endSession(officer.getUniqueId());
            Messages.send(officer, MessageKeys.TRACKING_SWITCHED_OFF, Messages.value("player", session.targetName));
            return true;
        }
        if (!HomelandSecurityPermission.OFFICER.has(officer)) {
            endSession(officer.getUniqueId());
            Messages.send(officer, MessageKeys.TRACKING_NO_LONGER_OFFICER, Messages.value("player", session.targetName));
            return true;
        }
        return false;
    }

    /**
     * A target who logs out holds the track rather than ending it, so logging out is no way to
     * shake an officer off: the bar clears, the officer is told once, and the trail picks up when
     * the target is back, from where they are then.
     */
    @Override
    protected boolean isWaiting(@NotNull Player officer, @NotNull TrackingSession session) {
        boolean offline = !isOnlineTo(officer.getUniqueId(), session);
        if (offline && !session.waiting) {
            session.waiting = true;
            officer.sendActionBar(Component.empty());
            Messages.send(officer, MessageKeys.TRACKING_TARGET_OFFLINE, Messages.value("player", session.targetName));
        } else if (!offline && session.waiting) {
            session.waiting = false;
            session.snapshot = null;
            Messages.send(officer, MessageKeys.TRACKING_TARGET_BACK, Messages.value("player", session.targetName));
        }
        return offline;
    }

    @Override
    protected boolean shouldStop(@NotNull Player officer, @NotNull TrackingSession session, @NotNull Location target) {
        // A hunt has no arrival: it ends by hand.
        return false;
    }

    @Override
    protected void render(
            @NotNull Player officer,
            @NotNull TrackingSession session,
            @NotNull Location target,
            @NotNull Map<String, String> basePlaceholders
    ) {
        Optional<PlayerTrackingSettings> loaded = trackingConfig();
        if (loaded.isEmpty()) {
            return;
        }
        PlayerTrackingSettings config = loaded.orElseThrow();

        basePlaceholders.put("%target_name%", session.targetName);

        Optional<Component> bar = isCompassBroken(session)
                ? config.getBrokenActionBar(basePlaceholders)
                : config.getActionBar(basePlaceholders);
        bar.ifPresent(officer::sendActionBar);
    }

    /**
     * A target in another world is the broken compass at its most literal: the session survives -
     * they may come back - but the needle has nothing true to say, so the broken template renders
     * with whatever the last snapshot yields.
     */
    @Override
    protected void onTargetWorldMismatch(@NotNull Player officer, @NotNull TrackingSession session) {
        Optional<PlayerTrackingSettings> loaded = trackingConfig();
        if (loaded.isEmpty() || session.snapshot == null) {
            return;
        }
        PlayerTrackingSettings config = loaded.orElseThrow();

        Map<String, String> placeholders = buildCompassPlaceholders(config, Positions.of(officer), session.snapshot);
        placeholders.put("%target_name%", session.targetName);

        config.getBrokenActionBar(placeholders).ifPresent(officer::sendActionBar);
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

    /** Whether the officer may know the target is here: one who is hidden from them has logged off, to them. */
    private boolean isOnlineTo(@NotNull UUID officerUniqueIdentifier, @NotNull TrackingSession session) {
        Player target = plugin.getServer().getPlayer(session.targetUniqueIdentifier);
        return target != null && target.isOnline() && visibility.canSee(officerUniqueIdentifier, session.targetUniqueIdentifier);
    }

    private @NotNull Optional<PlayerTrackingSettings> trackingConfig() {
        try {
            return Optional.of(playerTrackingConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }
}
