package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPosition;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPositionAndRotation;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Movement engine on top of client position packets. Positions are tracked with their world:
 * comparing bare coordinates across worlds produced false region/scene transitions for players
 * standing at coincident coordinates in another world.
 * <p>
 * Contract for subclasses:
 * <ul>
 *   <li>{@link #handleMovement} only ever compares positions within one world; on the first packet
 *       after a world change (or after join) {@link #handleFirstPosition} is called instead, so
 *       "was inside" reads as false and entries fire correctly.</li>
 *   <li>{@link #handleWorldChange} fires once when the tracked world changes, carrying the last
 *       position in the old world so subclasses can close out region/scene presence there.</li>
 * </ul>
 * Entries are evicted on disconnect, so a rejoin at the same coordinates produces a fresh
 * first-position transition instead of being swallowed by stale state.
 */
public abstract class AbstractMovementListener extends PacketListenerAbstract {

    /**
     * A tracked position: the world the player was in plus their coordinates there.
     */
    protected record TrackedPosition(@NotNull UUID worldId, @NotNull Vector position) {}

    private final @NotNull Map<UUID, TrackedPosition> lastPositions = new ConcurrentHashMap<>();

    @Override
    public void onPacketReceive(@NotNull PacketReceiveEvent event) {
        boolean position = event.getPacketType() == PacketType.Play.Client.PLAYER_POSITION;
        if (!position && event.getPacketType() != PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return; // no Bukkit player attached yet (login phase): no world to track against
        }

        Vector3d sent = position
                ? new WrapperPlayClientPlayerPosition(event).getPosition()
                : new WrapperPlayClientPlayerPositionAndRotation(event).getPosition();
        moved(event.getUser().getUUID(), player.getWorld().getUID(), new Vector(sent.getX(), sent.getY(), sent.getZ()));
    }

    /**
     * One position the client sent, read off its packet: compares it with the last one tracked for
     * the player and hands the change to the subclass. Public for the tests of each subclass, which
     * send positions without a packet. They are in the subclass's package, {@code scene} for the
     * crime scene's, which neither package-private nor {@code protected} would reach.
     *
     * @param playerId the moving player
     * @param worldId  the world the player is in
     * @param newPos   where the packet puts them
     */
    public final void moved(@NotNull UUID playerId, @NotNull UUID worldId, @NotNull Vector newPos) {
        // Read and replaced in one step: the main thread may set this player's position back to the
        // server's (trackServerPosition) between a separate read and write.
        TrackedPosition lastPosition = lastPositions.put(playerId, new TrackedPosition(worldId, newPos));
        boolean sameWorld = lastPosition != null && lastPosition.worldId().equals(worldId);

        if (lastPosition != null && sameWorld
                && lastPosition.position().getX() == newPos.getX()
                && lastPosition.position().getY() == newPos.getY()
                && lastPosition.position().getZ() == newPos.getZ()) {
            return;
        }

        if (lastPosition != null && !sameWorld) {
            handleWorldChange(playerId, lastPosition.worldId(), lastPosition.position());
        }

        if (lastPosition != null && sameWorld) {
            handleMovement(playerId, worldId, lastPosition.position(), newPos);
        } else {
            handleFirstPosition(playerId, worldId, newPos);
        }
    }

    /**
     * Sets the position tracked for a player to where the server has them, so the next packet is
     * compared with that. For a move the client sent and the server never applied: a correction or
     * a teleport back. Left at the client's, the tracker would hold them across a line they never
     * crossed, and their real crossing would fire nothing.
     *
     * @param playerId the player
     * @param worldId  the world the server has them in
     * @param position where the server has them
     */
    protected final void trackServerPosition(@NotNull UUID playerId, @NotNull UUID worldId, @NotNull Vector position) {
        lastPositions.put(playerId, new TrackedPosition(worldId, position));
    }

    @Override
    public void onUserDisconnect(@NotNull UserDisconnectEvent event) {
        // A connection dropped before login completes has no UUID yet, and it never tracked a
        // position either - nothing to evict. Without this the remove throws on the map lookup,
        // and PacketEvents reports it as an unhandled listener exception on every such disconnect.
        UUID playerId = event.getUser().getUUID();
        if (playerId == null) {
            return;
        }
        lastPositions.remove(playerId);
        handleDisconnect(playerId);
    }

    /**
     * Called once when a player disconnects, after their tracked position is forgotten, so subclasses
     * can forget what they keep for the player. Default: no-op.
     *
     * @param playerId the player who disconnected
     */
    protected void handleDisconnect(@NotNull UUID playerId) {
    }

    /**
     * Called once when the tracked world of a player changes, before the first
     * {@link #handleMovement} of the new world. Lets subclasses close out presence (region exits,
     * scene exits) in the world that was left. Default: no-op.
     *
     * @param playerId              the moving player
     * @param oldWorldId            the world that was left
     * @param lastPositionInOldWorld the last tracked position in that world
     */
    protected void handleWorldChange(
            @NotNull UUID playerId,
            @NotNull UUID oldWorldId,
            @NotNull Vector lastPositionInOldWorld
    ) {
    }

    /**
     * Called for every position change within a single world.
     *
     * @param playerId    the moving player
     * @param worldId     the world both positions belong to
     * @param oldPosition the previous position in this world
     * @param newPosition the new position
     */
    protected abstract void handleMovement(
            @NotNull UUID playerId,
            @NotNull UUID worldId,
            @NotNull Vector oldPosition,
            @NotNull Vector newPosition
    );

    /**
     * Called for the first position of a player after a join or a world change, when there is no
     * previous position in this world to compare with.
     *
     * @param playerId    the moving player
     * @param worldId     the world the position belongs to
     * @param newPosition the new position
     */
    protected abstract void handleFirstPosition(
            @NotNull UUID playerId,
            @NotNull UUID worldId,
            @NotNull Vector newPosition
    );
}
