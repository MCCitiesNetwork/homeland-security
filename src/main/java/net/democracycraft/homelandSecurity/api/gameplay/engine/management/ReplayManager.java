package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.replay.InvestigationReplay;
import net.democracycraft.homelandSecurity.api.gameplay.replay.Replay;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Owns every running replay and every viewer session.
 * <p>
 * Replays themselves are never persisted - a restart simply loses them. What is persisted, and
 * what this manager guards jealously, is the per-viewer session row: where the player stood and
 * what gamemode they had when they joined, written before they are moved and deleted only once
 * they are restored. Disconnection, {@code /hs replay stop} and a server shutdown all funnel into
 * the same restore.
 */
public interface ReplayManager {

    /**
     * Starts a replay of the case, or joins the one already playing it. The future completes once
     * the viewer is inside (session saved, teleported, actors visible), and fails when the
     * investigation type has no replay, when there is nothing to replay, or when the viewer is
     * already inside a different replay.
     */
    @NotNull CompletableFuture<? extends InvestigationReplay<?>> startOrJoin(
            @NotNull Investigation<?, ?> investigation,
            @NotNull Player viewer
    );

    /**
     * Takes the viewer out and restores them - location and gamemode - deleting their session
     * row. The last viewer leaving tears the replay down entirely.
     */
    void leave(@NotNull Player viewer);

    /**
     * Handles a disconnection: the viewer is dropped from the replay but their session row stays,
     * so the join-side restore can put them back where the command found them. Tears the replay
     * down when they were the last viewer.
     */
    void leaveOnDisconnect(@NotNull Player viewer);

    /**
     * Restores a joining player who still has a session row - the tail end of a disconnection or
     * a server shutdown mid-replay. Does nothing when there is no row.
     */
    void restoreIfPending(@NotNull Player player);

    boolean isViewing(@NotNull UUID playerUniqueIdentifier);

    @Nullable Replay getReplayByViewer(@NotNull UUID playerUniqueIdentifier);

    @Nullable Replay getReplayByInvestigation(@NotNull UUID investigationUniqueIdentifier);

    @NotNull Collection<Replay> getReplays();

    /** Every running replay assignable to the given type, exactly as the clue and tool registries answer it. */
    <ReplayType extends Replay> @NotNull Collection<ReplayType> getReplaysByType(@NotNull Class<ReplayType> replayTypeClass);

    /**
     * Whether the given packet NPC must stay hidden from this player because a replay they are
     * watching has not reached the moment it may appear - the corpse before the death moment.
     * Consulted by the NPC display listener before it re-spawns NPCs on chunk loads.
     */
    boolean shouldHideCorpseFromReplayViewer(@NotNull Player player, @NotNull PacketNPC packetNPC);

    /**
     * Re-renders for this viewer any of their replay's actors standing in the chunk their client
     * just loaded. A spawn sent for a chunk the client does not have is silently discarded, and
     * replay actors live outside the NPC registry that recovers everything else - without this, a
     * viewer teleported into the scene can simply not see some of its actors.
     */
    void refreshChunkForViewer(@NotNull Player viewer, @NotNull UUID worldUniqueIdentifier, int chunkX, int chunkZ);

    /**
     * Rebuilds the viewer's whole view of their replay from nothing - every actor, marker and the
     * corpse state, exactly as a fresh join renders them. The manual recovery for a client that
     * ended up missing an entity anyway; trusts no bookkeeping. Does nothing when they are not
     * viewing.
     */
    void refreshViewer(@NotNull Player viewer);

    /** Tears every replay down and restores every online viewer synchronously - the disable path. */
    void stopAll();
}
