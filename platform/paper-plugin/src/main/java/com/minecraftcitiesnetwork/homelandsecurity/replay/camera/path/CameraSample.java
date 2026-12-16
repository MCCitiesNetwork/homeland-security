package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One moment of the ride as the planner passes it between its phases: when, where the camera is
 * meant to be, what it watches from there, and enough of the why to describe the frame afterwards.
 * <p>
 * Planner-internal on purpose. A {@link com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraFrame}
 * is the finished, vouched-for article; a sample is still being argued with - the sight pass moves
 * it, the detour pass inserts more of them - and letting the intermediate shape escape the package
 * would let callers hold frames nobody validated.
 *
 * @param timeMs       when this moment is reached, in replay-clock milliseconds
 * @param position     where the camera sits
 * @param focus        the point it watches
 * @param watchedActor the actor the shot is about, empty for a travel moment that watches its
 *                     own route instead of a person
 * @param kind         what the shot is doing, which is what the frame's description narrates
 * @param angled       whether the sight pass had to move the camera off the composed line - an
 *                     orbit to a clear angle, a pull-in, or a hold copied from a neighbouring
 *                     moment because nothing at this one could see
 */
record CameraSample(
        long timeMs,
        @NotNull CameraPoint position,
        @NotNull CameraPoint focus,
        @NotNull Optional<UUID> watchedActor,
        @NotNull Kind kind,
        boolean angled
) {

    /** What the camera is doing at this moment of the ride. */
    enum Kind {
        /** Watching whoever attacks next, over the victim's shoulder. */
        ATTACKER,
        /** The victim strikes next: watching whoever they strike, over the victim's shoulder. */
        TARGET,
        /** Nobody left to attack: watching the victim from the held angle. */
        VICTIM,
        /** Past the death moment: watching the death site. */
        DEATH,
        /** Mid-detour around an obstacle, looking along the route. */
        TRAVEL
    }

    CameraSample {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(focus, "focus");
        Objects.requireNonNull(watchedActor, "watchedActor");
        Objects.requireNonNull(kind, "kind");
    }

    /** This moment with its camera somewhere else - what the sight pass answers with. */
    @NotNull CameraSample movedTo(@NotNull CameraPoint newPosition, boolean nowAngled) {
        return new CameraSample(timeMs, newPosition, focus, watchedActor, kind, nowAngled);
    }

    /** This moment holding another moment's shot, for a time where nothing could see at all. */
    @NotNull CameraSample holdingShotOf(@NotNull CameraSample other) {
        return new CameraSample(timeMs, other.position, other.focus, watchedActor, kind, true);
    }
}
