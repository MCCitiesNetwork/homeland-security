package net.democracycraft.homelandSecurity.internal.gameplay.region;

import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public class RegionImp implements Region {

    private final BoundingBox boundingBox;

    private final String identifier;

    private final Collection<UUID> members;

    private final Collection<UUID> owners;

    private final int priority;

    private final UUID worldUniqueIdentifier;

    private final Location teleportFlagLocation;

    private final @NotNull ProtectedRegion protectedRegion;

    public RegionImp(
            @NotNull BoundingBox boundingBox,
            @NotNull String identifier,
            @NotNull Collection<UUID> members,
            @NotNull Collection<UUID> owners,
            @NotNull UUID worldUniqueIdentifier,
            @Nullable Location teleportLocation,
            @NotNull ProtectedRegion protectedRegion,
            int priority
    ) {
        this.boundingBox = boundingBox;
        this.identifier = identifier;
        this.members = members;
        this.owners = owners;
        this.priority = priority;
        this.worldUniqueIdentifier = worldUniqueIdentifier;
        this.teleportFlagLocation = teleportLocation;
        this.protectedRegion = protectedRegion;
    }


    @Override
    public @NonNull BoundingBox getBoundingBox() {
        return boundingBox;
    }

    @Override
    public @NonNull String getIdentifier() {
        return identifier;
    }

    @Override
    public @NotNull Collection<UUID> getMembers() {
        return members;
    }

    @Override
    public @NotNull Collection<UUID> getOwners() {
        return owners;
    }

    @Override
    public @NotNull UUID getWorldUniqueIdentifier() {
        return worldUniqueIdentifier;
    }

    @Override
    public @NotNull Optional<Location> getTeleportFlagLocation() {
        return teleportFlagLocation == null ? Optional.empty() : Optional.of(teleportFlagLocation);
    }

    @Override
    public int getPriority() {
        return priority;
    }

    @Override
    public @NotNull ProtectedRegion getWorldGuardRegion() {
        return protectedRegion;
    }
}
