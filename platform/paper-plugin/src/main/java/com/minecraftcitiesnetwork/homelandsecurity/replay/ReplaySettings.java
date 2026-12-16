package com.minecraftcitiesnetwork.homelandsecurity.replay;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.bukkit.GameMode;
import com.minecraftcitiesnetwork.homelandsecurity.config.ParticleNames;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Configuration of fight replays: playback cadence and speed bounds, how the best-effort
 * reconstruction places attackers and paces projectiles, and how the viewer is presented.
 * <p>
 * What a route search may cost lives in {@code PathfindingSettings} instead: pathfinding serves
 * whoever needs a route, not replays alone.
 *
 * @param playFightPauses Whether a fresh replay plays the fight's quiet stretches in real time. A missing key loads as
 *        false, which is the wanted default: dead time skipped until somebody asks for it.
 * @param markerVictimMiniMessage Raw template; blank falls back to a plain default at the marker layer, never to markup.
 */
@ConfigSerializable
public record ReplaySettings(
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
        @Setting("marker-victim-minimessage") @Required @NotNull String markerVictimMiniMessage,
        @Setting("marker-suspect-minimessage") @Required @NotNull String markerSuspectMiniMessage,
        @Setting("marker-name-minimessage") @Required @NotNull String markerNameMiniMessage,
        @Setting("marker-next-attacker-minimessage") @Required @NotNull String markerNextAttackerMiniMessage,
        @Setting("marker-no-more-actions-minimessage") @Required @NotNull String markerNoMoreActionsMiniMessage,
        @Setting("marker-scale") double markerScale,
        @Setting("marker-vertical-offset-blocks") double markerVerticalOffsetBlocks,
        @Setting("projectile-speed-blocks-per-second") double projectileSpeedBlocksPerSecond,
        @Setting("firearm-projectile-speed-blocks-per-second") double firearmProjectileSpeedBlocksPerSecond,
        @Setting("firearm-tracer-particle") @Required @NotNull String firearmTracerParticle,
        @Setting("firearm-tracer-spacing-blocks") double firearmTracerSpacingBlocks,
        @Setting("firearm-muzzle-flash-particle") @Required @NotNull String firearmMuzzleFlashParticle,
        @Setting("gamemode-during-replay") @Required @NotNull String gamemodeDuringReplay,
        @Setting("viewer-teleport-offset-blocks") double viewerTeleportOffsetBlocks
) implements ParticleNames.Settings {

    /** The literal that means 'leave the viewer in whatever gamemode they already have'. */
    public static final @NotNull String GAMEMODE_CURRENT = "current";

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

    public ReplaySettings {
        minSpeedMultiplier = minSpeedMultiplier > 0 ? minSpeedMultiplier : DEFAULT_MIN_SPEED;
        meleeAttackerOffsetBlocks = meleeAttackerOffsetBlocks > 0 ? meleeAttackerOffsetBlocks : DEFAULT_MELEE_OFFSET;
        walkPaceBlocksPerSecond = walkPaceBlocksPerSecond > 0 ? walkPaceBlocksPerSecond : DEFAULT_WALK_PACE;
        markerScale = markerScale > 0 ? markerScale : DEFAULT_MARKER_SCALE;
        markerVerticalOffsetBlocks = markerVerticalOffsetBlocks >= 0 ? markerVerticalOffsetBlocks : DEFAULT_MARKER_VERTICAL_OFFSET;
        projectileSpeedBlocksPerSecond = projectileSpeedBlocksPerSecond > 0 ? projectileSpeedBlocksPerSecond : DEFAULT_PROJECTILE_SPEED;
        firearmProjectileSpeedBlocksPerSecond = firearmProjectileSpeedBlocksPerSecond > 0 ? firearmProjectileSpeedBlocksPerSecond
                : DEFAULT_FIREARM_PROJECTILE_SPEED;
        firearmTracerSpacingBlocks = firearmTracerSpacingBlocks > 0 ? firearmTracerSpacingBlocks : DEFAULT_FIREARM_TRACER_SPACING;
        viewerTeleportOffsetBlocks = viewerTeleportOffsetBlocks > 0 ? viewerTeleportOffsetBlocks : DEFAULT_VIEWER_OFFSET;
        // Zero is a documented disable, so only a negative - a malformed value - falls back.
        leadInSeconds = leadInSeconds >= 0 ? leadInSeconds : DEFAULT_LEAD_IN_SECONDS;
        pauseTrimMarginSeconds = pauseTrimMarginSeconds >= 0 ? pauseTrimMarginSeconds : DEFAULT_PAUSE_TRIM_MARGIN_SECONDS;
        // Blank means 'leave the viewer in the gamemode they have'.
        gamemodeDuringReplay = gamemodeDuringReplay.isBlank()
                ? GAMEMODE_CURRENT
                : gamemodeDuringReplay.strip();
        tickPeriodTicks = Math.max(1, tickPeriodTicks > 0 ? tickPeriodTicks : DEFAULT_TICK_PERIOD_TICKS);
        // The bounds first: the default speed is clamped into them, and a method of the record
        // would read them before they are stored.
        maxSpeedMultiplier = Math.max(minSpeedMultiplier, maxSpeedMultiplier > 0 ? maxSpeedMultiplier : DEFAULT_MAX_SPEED);
        defaultSpeedMultiplier = Math.clamp(defaultSpeedMultiplier > 0 ? defaultSpeedMultiplier : DEFAULT_SPEED,
                minSpeedMultiplier, maxSpeedMultiplier);
        // Never below the walk pace - a teleport threshold under it would snap walkable segments.
        teleportFallbackSpeedBlocksPerSecond = Math.max(walkPaceBlocksPerSecond,
                teleportFallbackSpeedBlocksPerSecond > 0 ? teleportFallbackSpeedBlocksPerSecond : DEFAULT_TELEPORT_FALLBACK_SPEED);
        // A blank name draws no particle.
        firearmTracerParticle = firearmTracerParticle.strip().toLowerCase(Locale.ROOT);
        firearmMuzzleFlashParticle = firearmMuzzleFlashParticle.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * The given magnitude forced into the configured bounds. A value that is not a number, which only a
     * modified client sends, is normal speed, so it cannot freeze a replay.
     */
    public double clampSpeed(double speedMultiplier) {
        double wanted = Double.isFinite(speedMultiplier) ? speedMultiplier : 1.0;
        return Math.clamp(wanted, minSpeedMultiplier(), maxSpeedMultiplier());
    }

    /** The two particles, by their keys in the file, for the loader to refuse a name that is not a particle. */
    @Override
    public @NotNull Map<String, String> particleNames() {
        return Map.of("firearm-tracer-particle", firearmTracerParticle,
                "firearm-muzzle-flash-particle", firearmMuzzleFlashParticle);
    }

    /** Whether a replayed gun shot is drawn as a line of particles; blank in the file switches it off. */
    public boolean drawsFirearmTracer() {
        return !firearmTracerParticle.isEmpty();
    }

    /** Whether a replayed gun shot puffs a particle at the muzzle; blank in the file switches it off. */
    public boolean drawsFirearmMuzzleFlash() {
        return !firearmMuzzleFlashParticle.isEmpty();
    }

    /** The lead-in in milliseconds. */
    public long leadInMs() {
        return Math.round(leadInSeconds * 1000.0D);
    }

    /** The margin kept around the action when fight pauses are trimmed, in milliseconds. */
    public long pauseTrimMarginMs() {
        return Math.round(pauseTrimMarginSeconds * 1000.0D);
    }

    /**
     * The gamemode to apply to a viewer while watching, or empty for 'leave them as they are' -
     * the meaning of the {@code 'current'} value and of anything unrecognisable. Restoration on
     * leave ignores this entirely and always reapplies the original.
     */
    public @NotNull Optional<GameMode> gameModeDuringReplay() {
        if (GAMEMODE_CURRENT.equalsIgnoreCase(gamemodeDuringReplay)) {
            return Optional.empty();
        }
        try {
            return Optional.of(GameMode.valueOf(gamemodeDuringReplay.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException unknownGameMode) {
            return Optional.empty();
        }
    }

    /** Whether the configured gamemode value is neither a real gamemode nor {@code 'current'}. */
    public boolean isGameModeValueMalformed() {
        if (GAMEMODE_CURRENT.equalsIgnoreCase(gamemodeDuringReplay)) {
            return false;
        }
        try {
            GameMode.valueOf(gamemodeDuringReplay.toUpperCase(Locale.ROOT));
            return false;
        } catch (IllegalArgumentException unknownGameMode) {
            return true;
        }
    }
}
