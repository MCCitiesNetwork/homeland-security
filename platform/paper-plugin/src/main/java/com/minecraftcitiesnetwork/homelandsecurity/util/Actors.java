package com.minecraftcitiesnetwork.homelandsecurity.util;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * How a staff member or the console is written into the audit trail: as text, not a UUID, so an
 * entry still reads when the player is gone. Every command, screen and service that records who
 * acted writes it here, so the form cannot drift between them.
 */
public final class Actors {

    private Actors() {
    }

    /**
     * The player's account as a UUID, or {@link PlayerNames#CONSOLE_ACTOR} for anything else. A name
     * would go stale when the player is renamed, and read afterwards as if it were current. The
     * account is shown by the name it has now, and {@link PlayerNames#displayActor} still reads the
     * {@code player:<name>} form that earlier rows hold. The console's words are the api's, which
     * also reads them back.
     */
    public static @NotNull String identifier(@NotNull CommandSender sender) {
        return sender instanceof Player player ? player.getUniqueId().toString() : PlayerNames.CONSOLE_ACTOR;
    }
}
