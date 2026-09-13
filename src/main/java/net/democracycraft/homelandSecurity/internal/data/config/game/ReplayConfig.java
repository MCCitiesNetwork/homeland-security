package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.bukkit.GameMode;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Optional;

/**
 * Configuration of fight replays: playback cadence and speed bounds, how the best-effort
 * reconstruction places attackers and paces projectiles, and how the viewer is presented.
 * <p>
 * What a route search may cost lives in {@code PathfindingConfig} instead: pathfinding serves
 * whoever needs a route, not replays alone.
 *
 * @param playFightPauses Whether a fresh replay plays the fight's quiet stretches in real time. A missing key loads as
 *        false, which is the wanted default: dead time skipped until somebody asks for it.
 * @param markerVictimMiniMessage Raw template; blank falls back to a plain default at the marker layer, never to markup.
 */
@ConfigSerializable
public record ReplayConfig(
        @Setting("tick-period-ticks") int tickPeriodTicks,
        @Setting("default-speed-multiplier") double defaultSpeedMultiplier,
        @Setting("min-speed-multiplier") double minSpeedMultiplier,
        @Setting("max-speed-multiplier") double maxSpeedMultiplier,
        @Setting("melee-attacker-offset-blocks") double meleeAttackerOffsetBlocks,
        @Setting("walk-pace-blocks-per-second") double walkPaceBlocksPerSecond,
        @Setting("teleport-fallback-speed-blocks-per-second") double teleportFallbackSpeedBlocksPerSecond,
        @Setting("lead-in-seconds") double leadInSeconds,
        @Setting("pause-trim-margin-seconds") double pauseTrimMarginSeconds,
        @Setting("play-fight-pauses") boolean playFightPauses,
        @Setting("marker-victim-minimessage") String markerVictimMiniMessage,
        @Setting("marker-suspect-minimessage") String markerSuspectMiniMessage,
        @Setting("marker-name-minimessage") String markerNameMiniMessage,
        @Setting("marker-next-attacker-minimessage") String markerNextAttackerMiniMessage,
        @Setting("marker-no-more-actions-minimessage") String markerNoMoreActionsMiniMessage,
        @Setting("marker-scale") double markerScale,
        @Setting("marker-vertical-offset-blocks") double markerVerticalOffsetBlocks,
        @Setting("projectile-speed-blocks-per-second") double projectileSpeedBlocksPerSecond,
        @Setting("firearm-projectile-speed-blocks-per-second") double firearmProjectileSpeedBlocksPerSecond,
        @Setting("firearm-tracer-particle") String firearmTracerParticle,
        @Setting("firearm-tracer-spacing-blocks") double firearmTracerSpacingBlocks,
        @Setting("firearm-muzzle-flash-particle") String firearmMuzzleFlashParticle,
        @Setting("gamemode-during-replay") String gamemodeDuringReplay,
        @Setting("viewer-teleport-offset-blocks") double viewerTeleportOffsetBlocks
) {

    public ReplayConfig {
        minSpeedMultiplier = minSpeedMultiplier > 0 ? minSpeedMultiplier : DEFAULT_MIN_SPEED;
        meleeAttackerOffsetBlocks = meleeAttackerOffsetBlocks > 0 ? meleeAttackerOffsetBlocks : DEFAULT_MELEE_OFFSET;
        walkPaceBlocksPerSecond = walkPaceBlocksPerSecond > 0 ? walkPaceBlocksPerSecond : DEFAULT_WALK_PACE;
        markerVictimMiniMessage = markerVictimMiniMessage == null ? "" : markerVictimMiniMessage;
        markerSuspectMiniMessage = markerSuspectMiniMessage == null ? "" : markerSuspectMiniMessage;
        markerNameMiniMessage = markerNameMiniMessage == null ? "" : markerNameMiniMessage;
        markerNextAttackerMiniMessage = markerNextAttackerMiniMessage == null ? "" : markerNextAttackerMiniMessage;
        markerNoMoreActionsMiniMessage = markerNoMoreActionsMiniMessage == null ? "" : markerNoMoreActionsMiniMessage;
        markerScale = markerScale > 0 ? markerScale : DEFAULT_MARKER_SCALE;
        markerVerticalOffsetBlocks = markerVerticalOffsetBlocks >= 0 ? markerVerticalOffsetBlocks : DEFAULT_MARKER_VERTICAL_OFFSET;
        projectileSpeedBlocksPerSecond = projectileSpeedBlocksPerSecond > 0 ? projectileSpeedBlocksPerSecond : DEFAULT_PROJECTILE_SPEED;
        firearmProjectileSpeedBlocksPerSecond = firearmProjectileSpeedBlocksPerSecond > 0 ? firearmProjectileSpeedBlocksPerSecond : DEFAULT_FIREARM_PROJECTILE_SPEED;
        firearmTracerSpacingBlocks = firearmTracerSpacingBlocks > 0 ? firearmTracerSpacingBlocks : DEFAULT_FIREARM_TRACER_SPACING;
        viewerTeleportOffsetBlocks = viewerTeleportOffsetBlocks > 0 ? viewerTeleportOffsetBlocks : DEFAULT_VIEWER_OFFSET;
    }

    /** The literal that means 'leave the viewer in whatever gamemode they already have'. */
    public static final String GAMEMODE_CURRENT = "current";

    private static final int DEFAULT_TICK_PERIOD_TICKS = 2;
    private static final double DEFAULT_SPEED = 1.0D;
    private static final double DEFAULT_MIN_SPEED = 0.25D;
    private static final double DEFAULT_MAX_SPEED = 8.0D;
    private static final double DEFAULT_MELEE_OFFSET = 1.5D;
    private static final double DEFAULT_WALK_PACE = 4.3D;
    private static final double DEFAULT_TELEPORT_FALLBACK_SPEED = 20.0D;
    private static final double DEFAULT_LEAD_IN_SECONDS = 3.0D;
    private static final double DEFAULT_PAUSE_TRIM_MARGIN_SECONDS = 0.75D;
    private static final double DEFAULT_MARKER_SCALE = 1.0D;
    private static final double DEFAULT_MARKER_VERTICAL_OFFSET = 0.4D;
    private static final double DEFAULT_PROJECTILE_SPEED = 45.0D;
    private static final double DEFAULT_FIREARM_PROJECTILE_SPEED = 200.0D;
    private static final double DEFAULT_FIREARM_TRACER_SPACING = 0.5D;
    private static final double DEFAULT_VIEWER_OFFSET = 5.0D;

    public long getTickPeriodTicks() {
        return Math.max(1, tickPeriodTicks > 0 ? tickPeriodTicks : DEFAULT_TICK_PERIOD_TICKS);
    }

    public double getDefaultSpeedMultiplier() {
        return clampSpeed(defaultSpeedMultiplier > 0 ? defaultSpeedMultiplier : DEFAULT_SPEED);
    }

    public double getMaxSpeedMultiplier() {
        double min = minSpeedMultiplier();
        double max = maxSpeedMultiplier > 0 ? maxSpeedMultiplier : DEFAULT_MAX_SPEED;
        return Math.max(min, max);
    }

    /** The given magnitude forced into the configured bounds. */
    public double clampSpeed(double speedMultiplier) {
        return Math.clamp(speedMultiplier, minSpeedMultiplier(), getMaxSpeedMultiplier());
    }

    /** Never below the walk pace - a teleport threshold under it would snap walkable segments. */
    public double getTeleportFallbackSpeedBlocksPerSecond() {
        double threshold = teleportFallbackSpeedBlocksPerSecond > 0
                ? teleportFallbackSpeedBlocksPerSecond
                : DEFAULT_TELEPORT_FALLBACK_SPEED;
        return Math.max(walkPaceBlocksPerSecond(), threshold);
    }

    /** Zero is a documented disable, so only a negative - a malformed value - falls back. */
    public long getLeadInMs() {
        double seconds = leadInSeconds >= 0 ? leadInSeconds : DEFAULT_LEAD_IN_SECONDS;
        return Math.round(seconds * 1000.0D);
    }

    public long getPauseTrimMarginMs() {
        double seconds = pauseTrimMarginSeconds >= 0 ? pauseTrimMarginSeconds : DEFAULT_PAUSE_TRIM_MARGIN_SECONDS;
        return Math.round(seconds * 1000.0D);
    }

    /** The tracer particle name as written, lower-cased; blank means draw no tracer. */
    public @NotNull String getFirearmTracerParticle() {
        return firearmTracerParticle.strip().toLowerCase(Locale.ROOT);
    }

    /** The muzzle flash particle name as written, lower-cased; blank means puff nothing. */
    public @NotNull String getFirearmMuzzleFlashParticle() {
        return firearmMuzzleFlashParticle.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * The gamemode to apply to a viewer while watching, or empty for 'leave them as they are' -
     * the meaning of the {@code 'current'} value and of anything unrecognisable. Restoration on
     * leave ignores this entirely and always reapplies the original.
     */
    public @NotNull Optional<GameMode> getGameModeDuringReplay() {
        if (gamemodeDuringReplay == null || gamemodeDuringReplay.isBlank()
                || GAMEMODE_CURRENT.equalsIgnoreCase(gamemodeDuringReplay.trim())) {
            return Optional.empty();
        }
        try {
            return Optional.of(GameMode.valueOf(gamemodeDuringReplay.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException unknownGameMode) {
            return Optional.empty();
        }
    }

    /** Whether the configured gamemode value is neither a real gamemode nor {@code 'current'}. */
    public boolean isGameModeValueMalformed() {
        if (gamemodeDuringReplay == null || gamemodeDuringReplay.isBlank()
                || GAMEMODE_CURRENT.equalsIgnoreCase(gamemodeDuringReplay.trim())) {
            return false;
        }
        try {
            GameMode.valueOf(gamemodeDuringReplay.trim().toUpperCase(Locale.ROOT));
            return false;
        } catch (IllegalArgumentException unknownGameMode) {
            return true;
        }
    }

    public @NotNull String getGamemodeDuringReplayRaw() {
        return gamemodeDuringReplay == null ? GAMEMODE_CURRENT : gamemodeDuringReplay;
    }
}
