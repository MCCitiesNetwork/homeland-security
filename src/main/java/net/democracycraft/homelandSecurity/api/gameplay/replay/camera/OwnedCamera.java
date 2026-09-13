package net.democracycraft.homelandSecurity.api.gameplay.replay.camera;

import org.jetbrains.annotations.NotNull;

/**
 * A {@link Camera} filming for someone - or something - in particular.
 * <p>
 * The owner type is deliberately open. A player's camera is an {@code OwnedCamera<UUID>}, because a
 * player is best held by identifier across relogs; a camera bound to an NPC, a region or a recorded
 * export can own through whatever type identifies it, without the camera module learning what any
 * of those are.
 *
 * @param <OwnerType> what identifies the party this camera films for
 */
public interface OwnedCamera<OwnerType> extends Camera {

    @NotNull OwnerType getOwner();
}
