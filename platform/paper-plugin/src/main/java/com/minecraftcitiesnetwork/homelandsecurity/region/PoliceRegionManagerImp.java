package com.minecraftcitiesnetwork.homelandsecurity.region;

import java.util.logging.Logger;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.FlagExpectedValue;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of {@link PoliceRegionManager} that loads and indexes police regions by type.
 * <p>
 * Uses a {@code Map<PoliceRegionType, Set<Region>>} for O(1) lookups by type.
 */
public class PoliceRegionManagerImp implements PoliceRegionManager {

    private final @NotNull RegionService regionService;
    private final @NotNull Supplier<PoliceRegionsSettings> config;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<PoliceRegionFlagRegistry> policeRegionFlagRegister;

    private final @NotNull Map<PoliceFlagType, Set<Region>> byType = new ConcurrentHashMap<>();

    /**
     * Secondary index by world UUID for filtered queries.
     */
    private final @NotNull Map<PoliceFlagType, Map<UUID, Set<Region>>> byTypeAndWorld = new ConcurrentHashMap<>();

    /**
     * Quick lookup set to check if a region is a police region of a specific type.
     */
    private final @NotNull Map<PoliceFlagType, Set<String>> regionIdsByType = new ConcurrentHashMap<>();

    public PoliceRegionManagerImp(
            @NotNull RegionService regionService,
            @NotNull Supplier<PoliceRegionsSettings> config,
            @NotNull Logger logger,
            @NotNull Supplier<PoliceRegionFlagRegistry> policeRegionFlagRegister
    ) {
        this.regionService = Objects.requireNonNull(regionService, "regionService");
        this.config = Objects.requireNonNull(config, "config");
        this.logger = logger;
        this.policeRegionFlagRegister = policeRegionFlagRegister;

        for (PoliceFlagType type : PoliceFlagType.values()) {
            byType.put(type, ConcurrentHashMap.newKeySet());
            byTypeAndWorld.put(type, new ConcurrentHashMap<>());
            regionIdsByType.put(type, ConcurrentHashMap.newKeySet());
        }
    }

    @Override
    public void loadRegions(@NotNull World world) {
        Objects.requireNonNull(world, "world");

        UUID worldId = world.getUID();

        for (PoliceFlagType type : PoliceFlagType.values()) {
            Map<UUID, Set<Region>> worldMap = worldsOf(type);
            Set<Region> oldRegions = worldMap.remove(worldId);
            if (oldRegions != null) {
                regionsOf(type).removeAll(oldRegions);
                forgetRegionIds(type, oldRegions);
            }
        }

        List<Region> allRegions = regionService.getRegionsIn(world);

        for (Region region : allRegions) {
            indexByMatchingTypes(region, world, worldId);
        }

        StyledLog.info(logger, "Regions",
                "Loaded " + allRegions.size() + " regions in world " + world.getName() + " (indexed police regions by type)");
    }

    private void forgetRegionIds(@NotNull PoliceFlagType type, @NotNull Set<Region> regions) {
        regions.forEach(region -> regionIdsOf(type).remove(buildRegionKey(region)));
    }

    private void indexByMatchingTypes(@NotNull Region region, @NotNull World world, @NotNull UUID worldId) {
        Arrays.stream(PoliceFlagType.values())
                .filter(type -> matchesPoliceType(region, world, type))
                .forEach(type -> addToIndex(region, type, worldId));
    }

    @Override
    public void loadAllWorlds() {
        for (World world : Bukkit.getWorlds()) {
            loadRegions(world);
        }
    }

    @Override
    public @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceFlagType type) {
        Objects.requireNonNull(type, "type");
        return Collections.unmodifiableSet(regionsOf(type));
    }

    @Override
    public @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceFlagType type, @NotNull World world) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");

        Map<UUID, Set<Region>> worldMap = worldsOf(type);
        Set<Region> regions = worldMap.get(world.getUID());
        return regions != null ? Collections.unmodifiableSet(regions) : Collections.emptySet();
    }

    @Override
    public boolean isPoliceRegionOfType(@NotNull Region region, @NotNull PoliceFlagType type) {
        Objects.requireNonNull(region, "region");
        Objects.requireNonNull(type, "type");
        return regionIdsOf(type).contains(buildRegionKey(region));
    }

    @Override
    public boolean isPoliceRegion(@NotNull Region region) {
        return getTypeForRegion(region).isPresent();
    }

    @Override
    public @NotNull Optional<PoliceFlagType> getTypeForRegion(@NotNull Region region) {
        return Arrays.stream(PoliceFlagType.values())
                .filter(type -> isPoliceRegionOfType(region, type))
                .findFirst();
    }

    @Override
    public @NotNull Map<PoliceFlagType, Collection<Region>> allPoliceRegions() {
        return Collections.unmodifiableMap(byType);
    }

    @Override
    public void clear() {
        for (PoliceFlagType type : PoliceFlagType.values()) {
            regionsOf(type).clear();
            worldsOf(type).clear();
            regionIdsOf(type).clear();
        }
    }

    public boolean isInsideRegion(@NotNull Vector position, @NotNull Region region) {
        return region.worldGuardRegion().contains(
                position.getBlockX(),
                position.getBlockY(),
                position.getBlockZ()
        );
    }

    @Override
    public boolean isInsideRegionOfType(@NotNull Vector position, @NotNull PoliceFlagType type) {
        var typedRegion = new ArrayList<Region>();
        allPoliceRegions().forEach((regionType, regions) -> {
            if(regionType.equals(type)) {
                typedRegion.addAll(regions);
            }
        });

        for (Region region : typedRegion) {
            if (isInsideRegion(position, region)) {
                return true;
            }
        }
        return false;
    }

    private void addToIndex(@NotNull Region region, @NotNull PoliceFlagType type, @NotNull UUID worldId) {
        regionsOf(type).add(region);
        worldsOf(type)
                .computeIfAbsent(worldId, _ -> ConcurrentHashMap.newKeySet())
                .add(region);
        regionIdsOf(type).add(buildRegionKey(region));
    }

    private @NotNull Set<Region> regionsOf(@NotNull PoliceFlagType type) {
        return Objects.requireNonNull(byType.get(type), "Every type is indexed when the manager is built.");
    }

    private @NotNull Map<UUID, Set<Region>> worldsOf(@NotNull PoliceFlagType type) {
        return Objects.requireNonNull(byTypeAndWorld.get(type), "Every type is indexed when the manager is built.");
    }

    private @NotNull Set<String> regionIdsOf(@NotNull PoliceFlagType type) {
        return Objects.requireNonNull(regionIdsByType.get(type), "Every type is indexed when the manager is built.");
    }

    private @NotNull String buildRegionKey(@NotNull Region region) {
        return region.worldUniqueIdentifier() + ":" + region.identifier();
    }

    private boolean matchesPoliceType(@NotNull Region region, @NotNull World world, @NotNull PoliceFlagType type) {
        String flagName = config.get().getFlagName(type);

        Map<Flag<?>, Object> flags = regionService.getFlags(region.identifier(), world);

        boolean needsAllow = type.equals(PoliceFlagType.JAIL)
                || type.equals(PoliceFlagType.PROCESSING_ROOM)
                || type.equals(PoliceFlagType.SOLITARY_CONFINEMENT)
                || type.equals(PoliceFlagType.JAIL_MINE);

        // check for easy expected types
        if (needsAllow) {
            if (flagName.isBlank()) {
                return false;
            }


            for (Map.Entry<Flag<?>, Object> entry : flags.entrySet()) {
                if (policeRegionFlagRegister.get().isFlagType(entry.getKey(), type)) {
                    Object actualValue = entry.getValue();
                    return actualValue != null && matchesFlagValue(actualValue, FlagExpectedValue.ALLOW);
                }
            }
        }


        for (Map.Entry<Flag<?>, Object> entry : flags.entrySet()) {
            if (entry.getKey().getName().equalsIgnoreCase(flagName)) {
                // has the flag, this flags expect complex strings like another region name

                return entry.getValue() instanceof String;
            }
        }


        return false;
    }

    private boolean matchesFlagValue(@NotNull Object actualValue, @NotNull FlagExpectedValue expected) {
        return switch (expected) {
            case ALLOW -> actualValue == StateFlag.State.ALLOW ||
                    (actualValue instanceof String s && s.equalsIgnoreCase("allow"));
            case DENY -> actualValue == StateFlag.State.DENY ||
                    (actualValue instanceof String s && s.equalsIgnoreCase("deny"));
            case TRUE -> Boolean.TRUE.equals(actualValue) ||
                    (actualValue instanceof String s && s.equalsIgnoreCase("true"));
            case FALSE -> Boolean.FALSE.equals(actualValue) ||
                    (actualValue instanceof String s && s.equalsIgnoreCase("false"));
            case ANY -> true;
        };
    }
}
