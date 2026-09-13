package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera;

import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.Camera;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPath;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default {@link Camera}: two locations and nothing else, exactly as the contract has it.
 * <p>
 * A camera puts nothing into the world - no entity, no packet. It is the piece of stage state
 * saying where a shot stands and what it watches, written every render tick by whoever drives it
 * (a controller along the path, freecam from wherever the player flew) and read by whoever wants
 * to know where the shot is. The stage-component calls are therefore pure bookkeeping: showing a
 * camera to a viewer records that it films for them, and hiding it forgets that, with no client
 * to talk to either way.
 * <p>
 * The two locations are cloned on every write and every read. Both ends of the exchange keep
 * mutating their copies - the controller reuses pose scratch, freecam hands over the player's own
 * location - and a shared instance would let one of those writes rewrite history behind the other.
 */
public class CameraImp implements Camera {

    /**
     * Built from the literal string the way {@code ReplayComponentKeys} builds the script-side
     * keys: a camera must be constructible - and testable - with no plugin instance in sight.
     */
    private static final NamespacedKey KEY =
            Objects.requireNonNull(NamespacedKey.fromString("homelandsecurity:replay_camera"));

    private final @NotNull UUID uniqueIdentifier = UUID.randomUUID();

    /** Bookkeeping only: who this camera films for, never who receives packets - it sends none. */
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();

    private @NotNull Location location;

    private @NotNull Location focusLocation;

    public CameraImp(@NotNull Location location, @NotNull Location focusLocation) {
        this.location = Objects.requireNonNull(location, "location").clone();
        this.focusLocation = Objects.requireNonNull(focusLocation, "focusLocation").clone();
    }

    @Override
    public @NotNull Location getLocation() {
        return location.clone();
    }

    @Override
    public void setLocation(@NotNull Location location) {
        this.location = Objects.requireNonNull(location, "location").clone();
    }

    @Override
    public @NotNull Location getFocusLocation() {
        return focusLocation.clone();
    }

    @Override
    public void setFocusLocation(@NotNull Location focusLocation) {
        this.focusLocation = Objects.requireNonNull(focusLocation, "focusLocation").clone();
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public void showTo(@NotNull Player viewer) {
        viewers.add(viewer.getUniqueId());
    }

    @Override
    public void hideFrom(@NotNull Player viewer) {
        viewers.remove(viewer.getUniqueId());
    }

    @Override
    public @NotNull Collection<UUID> getViewers() {
        return List.copyOf(viewers);
    }

    @Override
    public void destroy() {
        viewers.clear();
    }

    @Override
    public @NotNull NamespacedKey getNamespaceKey() {
        return KEY;
    }

    @Override
    public @NotNull Component getName() {
        return Component.text("Replay camera");
    }

    /** Where it stands and what it watches; the history of either is the {@link CameraPath}'s. */
    @Override
    public @NotNull Component getDescription() {
        return Component.text("A viewpoint into a replay: somewhere in the world, looking at something.");
    }
}
