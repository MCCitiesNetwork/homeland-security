package com.minecraftcitiesnetwork.homelandsecurity.api.npc;

import java.util.Collection;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface NPC {

    @NotNull UUID uniqueIdentifier();

    void spawn(@NotNull Player player);

    void despawn(@NotNull Player player);

    void destroy();

    @NotNull Location location();

    @NotNull World world();

    @NotNull Collection<UUID> viewers();
}
