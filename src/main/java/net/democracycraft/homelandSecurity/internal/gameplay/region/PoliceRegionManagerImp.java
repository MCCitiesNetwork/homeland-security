package net.democracycraft.homelandSecurity.internal.gameplay.region;

import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.FlagExpectedValue;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionType;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import net.democracycraft.homelandSecurity.internal.data.config.region.PoliceRegionsConfig;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of {@link PoliceRegionManager} that loads and indexes police regions by type.
 * <p>
 * Uses a {@code Map<PoliceRegionType, Set<Region>>} for O(1) lookups by type.
 */
public class PoliceRegionManagerImp implements PoliceRegionManager {

    private final RegionService regionService;
    private final PoliceRegionsConfig config;

    /**
     * Index of regions by police type. O(1) lookup per type.
     */
    private final Map<PoliceRegionType, Set<Region>> byType = new ConcurrentHashMap<>();

    /**
     * Secondary index by world UUID for filtered queries.
     */
    private final Map<PoliceRegionType, Map<UUID, Set<Region>>> byTypeAndWorld = new ConcurrentHashMap<>();

    /**
     * Quick lookup set to check if a region is a police region of a specific type.
     */
    private final Map<PoliceRegionType, Set<String>> regionIdsByType = new ConcurrentHashMap<>();

    public PoliceRegionManagerImp(@NotNull RegionService regionService, @NotNull PoliceRegionsConfig config) {
        this.regionService = Objects.requireNonNull(regionService, "regionService");
        this.config = Objects.requireNonNull(config, "config");

        for (PoliceRegionType type : PoliceRegionType.values()) {
            byType.put(type, ConcurrentHashMap.newKeySet());
            byTypeAndWorld.put(type, new ConcurrentHashMap<>());
            regionIdsByType.put(type, ConcurrentHashMap.newKeySet());
        }
    }

    @Override
    public void loadRegions(@NotNull World world) {
        Objects.requireNonNull(world, "world");

        UUID worldId = world.getUID();

        for (PoliceRegionType type : PoliceRegionType.values()) {
            Map<UUID, Set<Region>> worldMap = byTypeAndWorld.get(type);
            Set<Region> oldRegions = worldMap.remove(worldId);
            if (oldRegions != null) {
                byType.get(type).removeAll(oldRegions);
                for (Region region : oldRegions) {
                    regionIdsByType.get(type).remove(buildRegionKey(region));
                }
            }
        }

        List<Region> allRegions = regionService.getRegionsIn(world);

        for (Region region : allRegions) {
            for (PoliceRegionType type : PoliceRegionType.values()) {
                if (matchesPoliceType(region, world, type)) {
                    addToIndex(region, type, worldId);
                }
            }
        }
    }

    @Override
    public void loadAllWorlds() {
        for (World world : Bukkit.getWorlds()) {
            loadRegions(world);
        }
    }

    @Override
    public @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceRegionType type) {
        Objects.requireNonNull(type, "type");
        return Collections.unmodifiableSet(byType.get(type));
    }

    @Override
    public @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceRegionType type, @NotNull World world) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");

        Map<UUID, Set<Region>> worldMap = byTypeAndWorld.get(type);
        Set<Region> regions = worldMap.get(world.getUID());
        return regions != null ? Collections.unmodifiableSet(regions) : Collections.emptySet();
    }

    @Override
    public boolean isPoliceRegion(@NotNull Region region, @NotNull PoliceRegionType type) {
        Objects.requireNonNull(region, "region");
        Objects.requireNonNull(type, "type");
        return regionIdsByType.get(type).contains(buildRegionKey(region));
    }

    @Override
    public void clear() {
        for (PoliceRegionType type : PoliceRegionType.values()) {
            byType.get(type).clear();
            byTypeAndWorld.get(type).clear();
            regionIdsByType.get(type).clear();
        }
    }

    private void addToIndex(@NotNull Region region, @NotNull PoliceRegionType type, @NotNull UUID worldId) {
        byType.get(type).add(region);
        byTypeAndWorld.get(type)
                .computeIfAbsent(worldId, k -> ConcurrentHashMap.newKeySet())
                .add(region);
        regionIdsByType.get(type).add(buildRegionKey(region));
    }

    private String buildRegionKey(@NotNull Region region) {
        return region.getWorldUniqueIdentifier() + ":" + region.getIdentifier();
    }

    private boolean matchesPoliceType(@NotNull Region region, @NotNull World world, @NotNull PoliceRegionType type) {
        String flagName = config.getFlagName(type);
        FlagExpectedValue expectedValue = config.getExpectedValue(type);

        if (flagName == null || flagName.isBlank()) {
            return false;
        }

        Map<Flag<?>, Object> flags = regionService.getFlags(region.getIdentifier(), world);

        for (Map.Entry<Flag<?>, Object> entry : flags.entrySet()) {
            if (entry.getKey().getName().equalsIgnoreCase(flagName)) {
                return matchesFlagValue(entry.getValue(), expectedValue);
            }
        }

        return false;
    }

    private boolean matchesFlagValue(Object actualValue, @NotNull FlagExpectedValue expected) {
        if (actualValue == null) {
            return false;
        }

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
