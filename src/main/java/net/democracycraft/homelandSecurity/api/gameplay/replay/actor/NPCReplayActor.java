package net.democracycraft.homelandSecurity.api.gameplay.replay.actor;

import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.jetbrains.annotations.NotNull;

/**
 * An actor whose body is an {@link NPC}: the packet-rendered figure the viewers actually see.
 * <p>
 * Every actor the plugin renders today is one of these, but the split is not ceremony - it is
 * where "how the body is driven" stops being the replay's business. A future actor backed by
 * something that is not an NPC at all - a display-entity ghost, a client-side particle outline -
 * implements {@link ReplayActor} and nothing here changes.
 *
 * @param <NPCType> the kind of NPC behind this actor
 */
public interface NPCReplayActor<NPCType extends NPC> extends ReplayActor {

    /** The body itself. Spawning and despawning still go through the actor, which owns the pose. */
    @NotNull NPCType getNPC();

    /**
     * The client-side entity id of that body. Stable for the actor's whole life - per-viewer
     * despawns and respawns reuse it - which is what lets a marker ride it as a passenger and stay
     * mountable across a corpse swap.
     */
    int getNpcEntityId();
}
