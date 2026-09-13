package net.democracycraft.homelandSecurity.api.util.marker;

import org.bukkit.Location;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

/**
 * Where a {@link Marker} hangs: on an entity, or at a fixed point in the world.
 * <p>
 * An entity anchor identifies its entity by client-side entity id, not by a Bukkit handle,
 * because markers annotate packet entities - replay actors, corpses - that have no server-side
 * entity at all. A marker anchored to an entity rides it as a passenger, so the <em>client</em>
 * keeps the annotation glued to the entity through every movement packet; moving the marker
 * manually alongside its entity desyncs visibly, which is the whole reason for the passenger
 * design.
 * <p>
 * A point anchor is what makes this a marker system rather than a name-tag system: it can mark a
 * spot on the ground - a clue, a bloodstain, a vantage - with no entity involved.
 */
public sealed interface MarkerAnchor permits MarkerAnchor.EntityAnchor, MarkerAnchor.PointAnchor {

    /** Whether this anchor hangs on an entity ({@code true}) or at a world point ({@code false}). */
    boolean isEntity();

    /**
     * The client-side entity id the marker rides as a passenger.
     *
     * @throws IllegalStateException when {@link #isEntity()} is false
     */
    int getEntityId();

    /**
     * The fixed world point the marker floats at.
     *
     * @throws IllegalStateException when {@link #isEntity()} is true
     */
    @NotNull Location getLocation();

    /** An anchor riding the given client-side entity as a passenger. */
    @Contract("_ -> new")
    static @NotNull MarkerAnchor entity(int entityId) {
        return new EntityAnchor(entityId);
    }

    /** An anchor fixed at the given world point. The location is copied in. */
    @Contract("_ -> new")
    static @NotNull MarkerAnchor point(@NotNull Location location) {
        return new PointAnchor(location.clone());
    }

    /** The entity-riding anchor. */
    record EntityAnchor(int entityId) implements MarkerAnchor {

        @Override
        public boolean isEntity() {
            return true;
        }

        @Override
        public int getEntityId() {
            return entityId;
        }

        @Override
        public @NotNull Location getLocation() {
            throw new IllegalStateException("An entity anchor has no fixed location - it rides entity " + entityId + ".");
        }
    }

    /** The fixed-point anchor. {@link Location} is mutable, so it is copied in and copied out. */
    record PointAnchor(@NotNull Location location) implements MarkerAnchor {

        public PointAnchor {
            location = location.clone();
        }

        @Override
        public boolean isEntity() {
            return false;
        }

        @Override
        public int getEntityId() {
            throw new IllegalStateException("A point anchor rides no entity.");
        }

        @Override
        public @NotNull Location getLocation() {
            return location.clone();
        }
    }
}
