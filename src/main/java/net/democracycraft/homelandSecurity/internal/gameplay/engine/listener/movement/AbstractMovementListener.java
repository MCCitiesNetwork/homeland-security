package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.movement;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPosition;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPositionAndRotation;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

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
 *       after a world change (or after join) {@code oldPosition} is null, so "was inside" reads as
 *       false and entries fire correctly.</li>
 *   <li>{@link #handleWorldChange} fires once when the tracked world changes, carrying the last
 *       position in the old world so subclasses can close out region/scene presence there.</li>
 * </ul>
 * Entries are evicted on disconnect, so a rejoin at the same coordinates produces a fresh
 * (null-old) transition instead of being swallowed by stale state.
 */
public abstract class AbstractMovementListener extends PacketListenerAbstract {

    /**
     * A tracked position: the world the player was in plus their coordinates there.
     */
    protected record TrackedPosition(@NotNull UUID worldId, @NotNull Vector position) {}

    private final Map<UUID, TrackedPosition> lastPositions = new ConcurrentHashMap<>();

    @Override
    public void onPacketReceive(@NonNull PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.PLAYER_POSITION &&
                event.getPacketType() != PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION) {
            return;
        }

        double x, y, z;
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_POSITION) {
            var wrapper = new WrapperPlayClientPlayerPosition(event);
            x = wrapper.getPosition().getX();
            y = wrapper.getPosition().getY();
            z = wrapper.getPosition().getZ();
        } else {
            var wrapper = new WrapperPlayClientPlayerPositionAndRotation(event);
            x = wrapper.getPosition().getX();
            y = wrapper.getPosition().getY();
            z = wrapper.getPosition().getZ();
        }

        if (!(event.getPlayer() instanceof Player player)) {
            return; // no Bukkit player attached yet (login phase): no world to track against
        }

        UUID uid = event.getUser().getUUID();
        UUID worldId = player.getWorld().getUID();

        TrackedPosition lastPosition = lastPositions.get(uid);
        boolean sameWorld = lastPosition != null && lastPosition.worldId().equals(worldId);

        if (sameWorld
                && lastPosition.position().getX() == x
                && lastPosition.position().getY() == y
                && lastPosition.position().getZ() == z) {
            return;
        }

        Vector newPos = new Vector(x, y, z);
        lastPositions.put(uid, new TrackedPosition(worldId, newPos));

        if (lastPosition != null && !sameWorld) {
            handleWorldChange(uid, lastPosition.worldId(), lastPosition.position());
        }

        handleMovement(
                uid,
                worldId,
                sameWorld ? lastPosition.position() : null,
                newPos
        );
    }

    @Override
    public void onUserDisconnect(@NonNull UserDisconnectEvent event) {
        // A connection dropped before login completes has no UUID yet, and it never tracked a
        // position either - nothing to evict. Without this the remove throws on the map lookup,
        // and PacketEvents reports it as an unhandled listener exception on every such disconnect.
        UUID playerId = event.getUser().getUUID();
        if (playerId == null) {
            return;
        }
        lastPositions.remove(playerId);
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
     * @param oldPosition the previous position in this world, or null on the first packet after a
     *                    join or world change
     * @param newPosition the new position
     */
    protected abstract void handleMovement(
            @NotNull UUID playerId,
            @NotNull UUID worldId,
            @Nullable Vector oldPosition,
            @NotNull Vector newPosition
    );
}
