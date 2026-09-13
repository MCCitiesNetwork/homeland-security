package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera;

import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.OwnedCamera;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Default {@link OwnedCamera}: a {@link CameraImp} that additionally answers who it films for.
 * <p>
 * The controller seats every player behind an {@code OwnedCameraImp<UUID>} - a player is best held
 * by identifier across relogs - but the owner type stays open here for the same reason it is open
 * on the interface: a camera bound to an NPC or a recorded export owns through whatever identifies
 * it, and this class never needs to know what that is.
 *
 * @param <OwnerType> what identifies the party this camera films for
 */
public class OwnedCameraImp<OwnerType> extends CameraImp implements OwnedCamera<OwnerType> {

    private final @NotNull OwnerType owner;

    public OwnedCameraImp(@NotNull OwnerType owner, @NotNull Location location, @NotNull Location focusLocation) {
        super(location, focusLocation);
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    @Override
    public @NotNull OwnerType getOwner() {
        return owner;
    }
}
