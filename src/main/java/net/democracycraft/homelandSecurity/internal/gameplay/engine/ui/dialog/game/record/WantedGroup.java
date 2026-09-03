package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import org.jetbrains.annotations.NotNull;

/**
 * How the wanted list is split, in the order an officer needs it.
 * <p>
 * One list of everyone carrying a wanted level answers the wrong question. An officer looking at it
 * is usually asking who they could act on now, and that is the shortest of the three - it was
 * buried among names nobody can reach.
 */
public enum WantedGroup {

    /** Wanted and on the server, so someone can act on them. */
    ONLINE,

    /** Wanted but away. Still worth reading, never actionable. */
    OFFLINE,

    /** Everyone, which is what the screen used to be. */
    ALL;

    public boolean contains(@NotNull HomelandSecurity plugin, @NotNull CriminalRecord record) {
        boolean online = plugin.getServer().getPlayer(record.getOwnerUniqueIdentifier()) != null;

        return switch (this) {
            case ONLINE -> online;
            case OFFLINE -> !online;
            case ALL -> true;
        };
    }
}
