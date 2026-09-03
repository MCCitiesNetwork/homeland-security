package net.democracycraft.homelandSecurity.internal.gameplay.region;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.FlagExpectedValue;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import net.democracycraft.homelandSecurity.internal.data.config.region.PoliceRegionsConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.util.Vector;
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
    private final HomelandSecurity plugin;

    private final Map<PoliceFlagType, Set<Region>> byType = new ConcurrentHashMap<>();

    /**
     * Secondary index by world UUID for filtered queries.
     */
    private final Map<PoliceFlagType, Map<UUID, Set<Region>>> byTypeAndWorld = new ConcurrentHashMap<>();

    /**
     * Quick lookup set to check if a region is a police region of a specific type.
     */
    private final Map<PoliceFlagType, Set<String>> regionIdsByType = new ConcurrentHashMap<>();

    public PoliceRegionManagerImp(
            @NotNull RegionService regionService,
            @NotNull PoliceRegionsConfig config,
            @NotNull HomelandSecurity plugin
    ) {
        this.regionService = Objects.requireNonNull(regionService, "regionService");
        this.config = Objects.requireNonNull(config, "config");
        this.plugin = plugin;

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
            for (PoliceFlagType type : PoliceFlagType.values()) {
                if (matchesPoliceType(region, world, type)) {
                    addToIndex(region, type, worldId);
                }
            }
        }

        StyledLog.info(plugin.getComponentLogger(),
                Component.text()
                        .append(Component.text("Loaded ", NamedTextColor.GRAY))
                        .append(Component.text(allRegions.size(), NamedTextColor.GREEN, TextDecoration.BOLD))
                        .append(Component.text(" regions in world ", NamedTextColor.GRAY))
                        .append(Component.text(world.getName(), NamedTextColor.AQUA))
                        .append(Component.text(" (indexed police regions by type)", NamedTextColor.DARK_GRAY))
                        .build()
        );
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
        return Collections.unmodifiableSet(byType.get(type));
    }

    @Override
    public @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceFlagType type, @NotNull World world) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");

        Map<UUID, Set<Region>> worldMap = byTypeAndWorld.get(type);
        Set<Region> regions = worldMap.get(world.getUID());
        return regions != null ? Collections.unmodifiableSet(regions) : Collections.emptySet();
    }

    @Override
    public boolean isPoliceRegionOfType(@NotNull Region region, @NotNull PoliceFlagType type) {
        Objects.requireNonNull(region, "region");
        Objects.requireNonNull(type, "type");
        return regionIdsByType.get(type).contains(buildRegionKey(region));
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
    public @NotNull Map<PoliceFlagType, Collection<Region>> getAllPoliceRegions() {
        return Collections.unmodifiableMap(byType);
    }

    @Override
    public void clear() {
        for (PoliceFlagType type : PoliceFlagType.values()) {
            byType.get(type).clear();
            byTypeAndWorld.get(type).clear();
            regionIdsByType.get(type).clear();
        }
    }

    public boolean isInsideRegion(@NotNull Vector position, @NotNull Region region) {
        return region.getWorldGuardRegion().contains(
                position.getBlockX(),
                position.getBlockY(),
                position.getBlockZ()
        );
    }

    @Override
    public boolean isInsideRegionOfType(@NotNull Vector position, @NotNull PoliceFlagType type) {
        var typedRegion = new ArrayList<Region>();
        getAllPoliceRegions().forEach((regionType, regions) -> {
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
        byType.get(type).add(region);
        byTypeAndWorld.get(type)
                .computeIfAbsent(worldId, k -> ConcurrentHashMap.newKeySet())
                .add(region);
        regionIdsByType.get(type).add(buildRegionKey(region));
    }

    private @NotNull String buildRegionKey(@NotNull Region region) {
        return region.getWorldUniqueIdentifier() + ":" + region.getIdentifier();
    }

    private boolean matchesPoliceType(@NotNull Region region, @NotNull World world, @NotNull PoliceFlagType type) {
        String flagName = config.getFlagName(type);
        FlagExpectedValue expectedValue = null;

        Map<Flag<?>, Object> flags = regionService.getFlags(region.getIdentifier(), world);

        if (
                type.equals(PoliceFlagType.JAIL)
                || type.equals(PoliceFlagType.PROCESSING_ROOM)
                || type.equals(PoliceFlagType.SOLITARY_CONFINEMENT)
                || type.equals(PoliceFlagType.JAIL_MINE)
        ) {
            expectedValue = FlagExpectedValue.ALLOW;
        }

        // check for easy expected types
        if(expectedValue != null){
            if (flagName.isBlank()) {
                return false;
            }


            for (Map.Entry<Flag<?>, Object> entry : flags.entrySet()) {
                if (plugin.getPoliceRegionFlagRegister().isFlagType(entry.getKey(), type)) {
                    return matchesFlagValue(entry.getValue(), expectedValue);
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
