package com.minecraftcitiesnetwork.homelandsecurity.npc;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public abstract class NPCImp implements NPC {

    protected final @NotNull Plugin plugin;

    protected final @NotNull Location location;

    protected final @NotNull World world;

    // Concurrent set: spawn/despawn run per-player while destroy() iterates, and re-entries must not duplicate
    protected final @NotNull Set<UUID> viewers = ConcurrentHashMap.newKeySet();

    protected NPCImp(@NotNull Plugin plugin, @NotNull Location location) {
        this.plugin = plugin;
        this.location = location;
        this.world = Objects.requireNonNull(location.getWorld(), "location has no world");
    }


    @Override
    public @NotNull Location location() {
        return location;
    }

    @Override
    public @NotNull World world() {
        return world;
    }

    @Override
    public @NotNull Collection<UUID> viewers() {
        return viewers;
    }
}

