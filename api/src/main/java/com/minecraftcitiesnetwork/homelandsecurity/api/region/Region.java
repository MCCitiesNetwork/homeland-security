package com.minecraftcitiesnetwork.homelandsecurity.api.region;

import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Represents a protected region in the game world.
 * Immutable object
 * <p>
 * A region is defined by a bounding box and has associated members, owners, and flags that determine its behavior.
 */
public interface Region {

   @NotNull BoundingBox boundingBox();

   @NotNull String identifier();

   @NotNull Collection<UUID> members();

   @NotNull Collection<UUID> owners();

   @NotNull UUID worldUniqueIdentifier();

   @NotNull Optional<Location> teleportFlagLocation();

   int priority();

   @NotNull ProtectedRegion worldGuardRegion();
}
