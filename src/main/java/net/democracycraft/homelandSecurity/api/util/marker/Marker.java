package net.democracycraft.homelandSecurity.api.util.marker;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * One floating text annotation, rendered per-viewer: a role label over a replay actor, a note
 * pinned to a world point. A marker is invisible to anyone it was not shown to, and everything it
 * does is packets - nothing here exists server-side.
 * <p>
 * Where the marker hangs is its {@link MarkerAnchor}: over an entity (riding it as a passenger,
 * so the client keeps it synchronized through every movement) or at a fixed point in the world.
 */
public interface Marker {

    /** This marker's own identity - not the identity of anything it annotates. */
    @NotNull UUID getUniqueIdentifier();

    /** The text currently rendered. Multi-line content is one component with newlines inside. */
    @NotNull Component getContent();

    /**
     * Replaces the text and re-renders it for every current viewer. Setting content equal to the
     * current content sends nothing, so callers may set unconditionally every tick.
     */
    void setContent(@NotNull Component content);

    /** Size multiplier of the rendered text; {@code 1.0} is vanilla text-display size. */
    double getScale();

    @NotNull MarkerAnchor getAnchor();

    /** Renders the marker for one viewer. Showing to a current viewer is a no-op. */
    void showTo(@NotNull Player viewer);

    /**
     * Renders the marker for one viewer again, registering them if they were not one. The client
     * silently discards display entities with the chunks that carried them, so whoever respawns
     * the annotated entity after a chunk load re-sends the marker through this - {@link #showTo}
     * would see a known viewer and skip.
     */
    void refreshFor(@NotNull Player viewer);

    /** Removes the marker from one viewer's world. Hiding from a non-viewer is a no-op. */
    void hideFrom(@NotNull Player viewer);

    /** The players currently seeing this marker. */
    @NotNull Collection<UUID> getViewers();

    /** Hides from every viewer and releases everything the marker holds. Not restartable. */
    void destroy();
}
