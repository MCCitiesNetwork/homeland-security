package net.democracycraft.homelandSecurity.api.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * Builds the timeline a replay plays. This is the seam the whole system pivots on: today's
 * factory reconstructs movement best-effort from the recorded attacks, and a future one backed by
 * an exact movement recorder replaces it without a line of playback changing.
 *
 * @param <InvestigationType> the investigation type this factory can script
 */
public interface ReplayTimelineFactory<InvestigationType extends Investigation<?, ?>> {

    /**
     * Scripts the timeline for the given case. Completes off the main thread - position
     * reconstruction and pathfinding are not tick work. Fails the future when there is nothing to
     * replay (no attacks, or no killing blow to anchor the end).
     */
    @NotNull CompletableFuture<ReplayTimeline> createTimeline(@NotNull InvestigationType investigation);
}
