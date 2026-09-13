package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * What the camera controller may ask about a replay's actors, and nothing more.
 * <p>
 * Spectating an actor needs exactly three answers - does this actor have a body to lock a client
 * camera to, is that body on stage right now, and where is it - and the replay already owns all
 * three, entrance thresholds and corpse swaps included. This seam hands the controller those
 * answers without handing it the replay: the replay implements it off its own presence bookkeeping,
 * and a test scripts a fixture.
 */
public interface CameraActorDirectory {

    /**
     * The client-side entity id of the actor's body, or empty when the actor has none - an actor
     * without a body cannot be watched through, the same way it cannot carry a marker.
     */
    @NotNull OptionalInt entityIdOf(@NotNull UUID actorUniqueIdentifier);

    /**
     * Whether the actor currently stands on stage. Answered by the replay's own presence rules -
     * an actor before its entrance, or a victim past the death moment, is off stage on purpose,
     * and a spectate through it must end rather than stare at a despawned body.
     */
    boolean isOnStage(@NotNull UUID actorUniqueIdentifier);

    /** Where the actor's body currently stands, or null for an actor this replay does not have. */
    @Nullable Location locationOf(@NotNull UUID actorUniqueIdentifier);
}
