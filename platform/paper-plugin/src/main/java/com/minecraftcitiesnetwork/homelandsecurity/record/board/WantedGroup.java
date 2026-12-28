package com.minecraftcitiesnetwork.homelandsecurity.record.board;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * How the wanted list is split, in the order an officer needs it.
 * <p>
 * One list of everyone carrying a wanted level answers the wrong question. An officer looking at it
 * is usually asking who they could act on now, and that is the shortest of the three - it was
 * buried among names nobody can reach.
 */
public enum WantedGroup {

    /** Wanted and on the server, as far as the viewer may know, so someone can act on them. */
    ONLINE,

    /** Wanted but away. Still worth reading, never actionable. */
    OFFLINE,

    /** Everyone, which is what the screen used to be. */
    ALL;

    public boolean contains(@NotNull Visibility visibility, @NotNull Player viewer, @NotNull CriminalRecord record) {
        boolean online = visibility.find(viewer, record.ownerUniqueIdentifier()).isPresent();

        return switch (this) {
            case ONLINE -> online;
            case OFFLINE -> !online;
            case ALL -> true;
        };
    }
}
