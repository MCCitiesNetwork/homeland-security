package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponentKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraFrame;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Immutable implementation of {@link CameraFrame}. Locations are cloned in and out - a
 * {@code Location} is mutable, and a frame that could be edited through its own getter would not be
 * the vouched-for shot the planner authored.
 * <p>
 * Per the component's design, each frame writes its own name and description - who is being
 * watched, when, and from where - instead of answering from shared constants the way keyframes do.
 * The watched actor appears as the short form of their UUID: a plan runs against a timeline, not a
 * server, so there is no profile to resolve a display name from, and inventing one here would put
 * a wrong name in front of whoever reads the shot list.
 */
final class CameraFrameImp implements CameraFrame {

    private final @NotNull Location location;
    private final long timeMs;
    private final @NotNull Location focusLocation;
    private final @NotNull Component name;
    private final @NotNull Component description;

    CameraFrameImp(
            @NotNull Location location,
            long timeMs,
            @NotNull Location focusLocation,
            @NotNull Component name,
            @NotNull Component description
    ) {
        this.location = Objects.requireNonNull(location, "location").clone();
        this.timeMs = timeMs;
        this.focusLocation = Objects.requireNonNull(focusLocation, "focusLocation").clone();
        this.name = Objects.requireNonNull(name, "name");
        this.description = Objects.requireNonNull(description, "description");
    }

    /** A finished sample as a frame, narrating its own moment. */
    static @NotNull CameraFrameImp describing(@NotNull CameraSample sample, @NotNull World world) {
        String clock = clock(sample.timeMs());
        return new CameraFrameImp(
                new Location(world, sample.position().x(), sample.position().y(), sample.position().z()),
                sample.timeMs(),
                new Location(world, sample.focus().x(), sample.focus().y(), sample.focus().z()),
                Component.text("Camera frame at " + clock),
                Component.text(describe(sample, clock)));
    }

    private static @NotNull String describe(@NotNull CameraSample sample, @NotNull String clock) {
        return switch (sample.kind()) {
            case ATTACKER -> "Watching attacker " + shortIdOf(sample) + " at " + clock
                    + (sample.angled() ? ", from an angled vantage beside the victim" : ", from behind the victim");
            case TARGET -> "Watching " + shortIdOf(sample) + ", about to be struck by the victim, at "
                    + clock + (sample.angled() ? ", from an angled vantage beside the victim" : ", from behind the victim");
            case VICTIM -> "Watching victim " + shortIdOf(sample) + " at " + clock
                    + ", holding the last camera angle";
            case DEATH -> "Watching the death site of victim " + shortIdOf(sample) + " at " + clock;
            case TRAVEL -> "Flying to the next shot at " + clock + ", looking along the route";
        };
    }

    /**
     * The first block of the UUID - enough to tell the shot list's actors apart, honest about not
     * being a name.
     */
    private static @NotNull String shortIdOf(@NotNull CameraSample sample) {
        return sample.watchedActor().map(actor -> actor.toString().substring(0, 8)).orElse("unknown");
    }

    /** The replay clock as minutes and seconds, the way a viewer reads a playhead. */
    private static @NotNull String clock(long timeMs) {
        long totalSeconds = timeMs / 1_000L;
        return totalSeconds / 60L + ":" + String.format("%02d", totalSeconds % 60L);
    }

    @Override
    public @NotNull NamespacedKey namespaceKey() {
        return ReplayComponentKeys.CAMERA_FRAME;
    }

    @Override
    public @NotNull Component name() {
        return name;
    }

    @Override
    public @NotNull Component description() {
        return description;
    }

    @Override
    public @NotNull Location location() {
        return location.clone();
    }

    @Override
    public long timeMs() {
        return timeMs;
    }

    @Override
    public @NotNull Location focusLocation() {
        return focusLocation.clone();
    }
}
