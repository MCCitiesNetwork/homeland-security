package com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponentKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayScriptComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The complete script of a replay: one track per actor over a shared clock starting at zero.
 * Immutable once built - playback reads it, never edits it.
 */
public interface ReplayTimeline extends ReplayScriptComponent {

    /**
     * Defaulted here rather than implemented per class: the answer is the same shared constant for
     * every timeline that will ever exist, and a default cannot be got wrong by a future
     * implementation the way a copied constructor line can.
     */
    @Override
    default @NotNull NamespacedKey namespaceKey() {
        return ReplayComponentKeys.TIMELINE;
    }

    @Override
    default @NotNull Component name() {
        return ReplayComponentKeys.TIMELINE_NAME;
    }

    @Override
    default @NotNull Component description() {
        return ReplayComponentKeys.TIMELINE_DESCRIPTION;
    }

    /** Total length in milliseconds; the playhead lives in {@code [0, durationMs]}. */
    long durationMs();

    /** The world every track plays out in. A fight never spans worlds. */
    @NotNull UUID worldUniqueIdentifier();

    @NotNull List<ReplayActorTrack> tracks();

    /** The actor's track, empty when the timeline has none for them. */
    @NotNull Optional<ReplayActorTrack> getTrack(@NotNull UUID actorUniqueIdentifier);
}
