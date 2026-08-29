package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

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

   @NotNull BoundingBox getBoundingBox();

   @NotNull String getIdentifier();

   @NotNull Collection<UUID> getMembers();

   @NotNull Collection<UUID> getOwners();

   @NotNull UUID getWorldUniqueIdentifier();

   @NotNull Optional<Location> getTeleportFlagLocation();

   int getPriority();

   @NotNull ProtectedRegion getWorldGuardRegion();
}
