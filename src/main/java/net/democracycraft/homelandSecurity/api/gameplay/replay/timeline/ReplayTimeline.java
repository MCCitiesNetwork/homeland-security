package net.democracycraft.homelandSecurity.api.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentKeys;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayScriptComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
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
    default @NotNull NamespacedKey getNamespaceKey() {
        return ReplayComponentKeys.TIMELINE;
    }

    @Override
    default @NotNull Component getName() {
        return ReplayComponentKeys.TIMELINE_NAME;
    }

    @Override
    default @NotNull Component getDescription() {
        return ReplayComponentKeys.TIMELINE_DESCRIPTION;
    }

    /** Total length in milliseconds; the playhead lives in {@code [0, durationMs]}. */
    long getDurationMs();

    /** The world every track plays out in. A fight never spans worlds. */
    @NotNull UUID getWorldUniqueIdentifier();

    @NotNull List<ReplayActorTrack> getTracks();

    @Nullable ReplayActorTrack getTrack(@NotNull UUID actorUniqueIdentifier);
}
