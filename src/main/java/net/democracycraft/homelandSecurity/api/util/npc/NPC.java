package net.democracycraft.homelandSecurity.api.util.npc;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface NPC {

    UUID getUniqueIdentifier();

    void spawn(@NotNull Player player);

    void despawn(@NotNull Player player);

    void destroy();

}
