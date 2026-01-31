package net.democracycraft.homelandSecurity.internal.util.npc;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public abstract class NPCImp implements NPC {

    protected final HomelandSecurity plugin;

    protected final Location location;

    protected final World world;

    protected final List<UUID> viewers = new ArrayList<>();

    protected NPCImp(@NotNull HomelandSecurity plugin, @NonNull Location location) {
        this.plugin = plugin;
        this.location = location;
        this.world = location.getWorld();
    }


    @Override
    public @NonNull Location getLocation() {
        return location;
    }

    @Override
    public @NonNull World getWorld() {
        return world;
    }

    @Override
    public @NotNull Collection<UUID> getViewers() {
        return viewers;
    }
}

