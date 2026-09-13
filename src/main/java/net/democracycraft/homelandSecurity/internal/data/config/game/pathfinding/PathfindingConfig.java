package net.democracycraft.homelandSecurity.internal.data.config.game.pathfinding;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * What a walkable-route search is allowed to cost and how far it may reach.
 * <p>
 * Kept apart from any one feature's config because pathfinding serves whoever needs a route - the
 * replay actors today, anything else tomorrow - and because these are performance dials: a search
 * copies chunks on the main thread before it can run, so raising the region is paid for in tick
 * time, not just in memory.
 */
@ConfigSerializable
public record PathfindingConfig(
        @Setting("max-iterations") int maxIterations,
        @Setting("max-path-length") int maxPathLength,
        @Setting("region-padding-blocks") int regionPaddingBlocks,
        @Setting("max-chunks-per-request") int maxChunksPerRequest,
        @Setting("endpoint-scan-up-blocks") int endpointScanUpBlocks,
        @Setting("endpoint-scan-down-blocks") int endpointScanDownBlocks,
        @Setting("reachability-max-iterations") int reachabilityMaxIterations,
        @Setting("reachability-max-path-length") int reachabilityMaxPathLength,
        @Setting("reachability-region-padding-blocks") int reachabilityRegionPaddingBlocks,
        @Setting("reachability-max-chunks-per-request") int reachabilityMaxChunksPerRequest
) {

    public PathfindingConfig {
        maxIterations = maxIterations > 0 ? maxIterations : 4000;
        maxPathLength = maxPathLength > 0 ? maxPathLength : 128;
        regionPaddingBlocks = regionPaddingBlocks >= 0 ? regionPaddingBlocks : 16;
        maxChunksPerRequest = maxChunksPerRequest > 0 ? maxChunksPerRequest : 256;
        endpointScanUpBlocks = endpointScanUpBlocks >= 0 ? endpointScanUpBlocks : 2;
        endpointScanDownBlocks = endpointScanDownBlocks >= 0 ? endpointScanDownBlocks : 4;
        reachabilityMaxIterations = reachabilityMaxIterations > 0 ? reachabilityMaxIterations : 3000;
        reachabilityMaxPathLength = reachabilityMaxPathLength > 0 ? reachabilityMaxPathLength : 96;
        reachabilityRegionPaddingBlocks = reachabilityRegionPaddingBlocks >= 0 ? reachabilityRegionPaddingBlocks : 8;
        reachabilityMaxChunksPerRequest = reachabilityMaxChunksPerRequest > 0 ? reachabilityMaxChunksPerRequest : 64;
    }

}
