package net.democracycraft.homelandSecurity.api.gameplay.replay;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * The stage side of a replay: something rendered into the world, for some viewers and nobody else,
 * that lives until it is destroyed. An actor, a marker.
 * <p>
 * The whole family is per-viewer by construction - everything a stage component puts on screen is
 * packets addressed to the players watching, so a bystander walking past a replay sees an empty
 * field. That is why showing and hiding are the primitives here rather than a global 'spawn': the
 * question is never whether the thing exists, only who is being shown it.
 * <p>
 * Unlike a {@link ReplayScriptComponent}, a stage component has an identity of its own and a
 * lifecycle to match: a replay holds handles to these, hands them to viewers, and destroys them.
 */
public interface ReplayStageComponent extends ReplayComponent {

    /** This component's own identity, distinct from the kind its namespaced key names. */
    @NotNull UUID getUniqueIdentifier();

    /** Renders the component for one viewer, as it stands right now. Showing twice is a no-op. */
    void showTo(@NotNull Player viewer);

    /** Removes it from one viewer's world. Hiding from a non-viewer is a no-op. */
    void hideFrom(@NotNull Player viewer);

    /** The players currently being shown this component. */
    @NotNull Collection<UUID> getViewers();

    /**
     * Releases everything the component put into the world - packets, entities, tasks - and hides
     * it from every viewer. A destroyed component is never restarted; a replay builds new ones.
     */
    void destroy();
}
