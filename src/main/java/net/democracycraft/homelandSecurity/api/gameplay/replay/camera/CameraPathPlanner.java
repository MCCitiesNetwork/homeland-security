package net.democracycraft.homelandSecurity.api.gameplay.replay.camera;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * Authors the {@link CameraPath} for a timeline: where the camera should stand and what it should
 * watch, moment by moment, before anyone presses play.
 * <p>
 * Planning reads the world - a shot is only authored where the sight line to its focus is clear,
 * and the ride between shots must not cut through anything a camera cannot credibly pass - so it
 * captures terrain on the main thread and searches it elsewhere, like every other world-reading
 * search in this plugin. The future completes off the main thread.
 * <p>
 * A plan can honestly fail: a world mid-unload, a timeline too small to film, terrain the search
 * could not clear. A failed future means <em>no ride exists</em> - the caller shows the replay
 * without a camera rather than inventing a bad one.
 */
public interface CameraPathPlanner {

    /**
     * Authors the ride for this timeline.
     *
     * @param timeline the script being filmed
     * @param world    the world it plays out in
     * @return the finished path, or a failed future when no credible ride could be authored
     */
    @NotNull CompletableFuture<CameraPath> plan(@NotNull ReplayTimeline timeline, @NotNull World world);
}
