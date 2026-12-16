package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public class RegionImp implements Region {

    private final @NotNull BoundingBox boundingBox;

    private final @NotNull String identifier;

    private final @NotNull Collection<UUID> members;

    private final @NotNull Collection<UUID> owners;

    private final int priority;

    private final @NotNull UUID worldUniqueIdentifier;

    private final @Nullable Location teleportFlagLocation;

    private final @NotNull ProtectedRegion protectedRegion;

    /** A region with a teleport location. */
    public RegionImp(
            @NotNull BoundingBox boundingBox,
            @NotNull String identifier,
            @NotNull Collection<UUID> members,
            @NotNull Collection<UUID> owners,
            @NotNull UUID worldUniqueIdentifier,
            @NotNull Location teleportLocation,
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

    /** A region with no teleport location. */
    public RegionImp(
            @NotNull BoundingBox boundingBox,
            @NotNull String identifier,
            @NotNull Collection<UUID> members,
            @NotNull Collection<UUID> owners,
            @NotNull UUID worldUniqueIdentifier,
            @NotNull ProtectedRegion protectedRegion,
            int priority
    ) {
        this.boundingBox = boundingBox;
        this.identifier = identifier;
        this.members = members;
        this.owners = owners;
        this.priority = priority;
        this.worldUniqueIdentifier = worldUniqueIdentifier;
        this.teleportFlagLocation = null;
        this.protectedRegion = protectedRegion;
    }

    @Override
    public @NotNull BoundingBox boundingBox() {
        return boundingBox;
    }

    @Override
    public @NotNull String identifier() {
        return identifier;
    }

    @Override
    public @NotNull Collection<UUID> members() {
        return members;
    }

    @Override
    public @NotNull Collection<UUID> owners() {
        return owners;
    }

    @Override
    public @NotNull UUID worldUniqueIdentifier() {
        return worldUniqueIdentifier;
    }

    @Override
    public @NotNull Optional<Location> teleportFlagLocation() {
        return Optional.ofNullable(teleportFlagLocation);
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public @NotNull ProtectedRegion worldGuardRegion() {
        return protectedRegion;
    }
}
