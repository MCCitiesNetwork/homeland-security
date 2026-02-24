package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.UUID;

public class RegionImp implements Region {

    private final BoundingBox boundingBox;

    private final String identifier;

    private final Collection<UUID> members;

    private final Collection<UUID> owners;

    private final int priority;

    private final UUID worldUniqueIdentifier;

    public RegionImp(
            @NotNull BoundingBox boundingBox,
            @NotNull String identifier,
            @NotNull Collection<UUID> members,
            @NotNull Collection<UUID> owners,
            @NotNull UUID worldUniqueIdentifier,
            int priority
    ) {
        this.boundingBox = boundingBox;
        this.identifier = identifier;
        this.members = members;
        this.owners = owners;
        this.priority = priority;
        this.worldUniqueIdentifier = worldUniqueIdentifier;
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
    public int getPriority() {
        return priority;
    }
}
