package net.democracycraft.homelandSecurity.internal.util;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * How a staff member or the console is written into the audit trail: as text, not a UUID, so an
 * entry still reads when the player is gone. Every command, screen and service that records who
 * acted writes it here, so the form cannot drift between them.
 */
public final class Actors {

    /** What a player's name follows: {@code player:Steve}. */
    public static final String PLAYER_PREFIX = "player:";

    /** The console, which has no name to follow a prefix. */
    public static final String CONSOLE = "admin:console";

    private Actors() {
    }

    /** {@code player:<name>} for a player, {@link #CONSOLE} for anything else. */
    public static @NotNull String identifier(@NotNull CommandSender sender) {
        return sender instanceof Player player ? PLAYER_PREFIX + player.getName() : CONSOLE;
    }
}
