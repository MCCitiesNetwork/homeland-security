package net.democracycraft.homelandSecurity.internal.data.config.game.replay;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The judgement calls the reconstruction makes about recorded data: what counts as a move at all,
 * what counts as activity worth watching, and how long the moments around an attack last.
 * <p>
 * Attacks record where the victim stood and nothing else, so every one of these decides how much
 * the replay is willing to infer. They were constants inside the factory and the pause cutter;
 * they belong to whoever tunes what a replay looks like.
 *
 * @param entranceDistanceBlocks Zero is a documented disable - the actor simply starts at its first attack, no walk-in.
 */
@ConfigSerializable
public record ReplayReconstructionConfig(
        @Setting("micro-jitter-blocks") double microJitterBlocks,
        @Setting("entrance-distance-blocks") double entranceDistanceBlocks,
        @Setting("min-hold-slack-millis") long minHoldSlackMillis,
        @Setting("activity-position-epsilon-blocks") double activityPositionEpsilonBlocks,
        @Setting("authored-facing-window-millis") long authoredFacingWindowMillis,
        @Setting("weapon-draw-window-millis") long weaponDrawWindowMillis
) {

    public ReplayReconstructionConfig {
        microJitterBlocks = microJitterBlocks > 0 ? microJitterBlocks : 0.05D;
        entranceDistanceBlocks = entranceDistanceBlocks >= 0 ? entranceDistanceBlocks : 4.0D;
        minHoldSlackMillis = minHoldSlackMillis >= 0 ? minHoldSlackMillis : 50L;
        activityPositionEpsilonBlocks = activityPositionEpsilonBlocks > 0 ? activityPositionEpsilonBlocks : 0.05D;
        authoredFacingWindowMillis = authoredFacingWindowMillis >= 0 ? authoredFacingWindowMillis : 300L;
        weaponDrawWindowMillis = weaponDrawWindowMillis >= 0 ? weaponDrawWindowMillis : 900L;
    }

}
