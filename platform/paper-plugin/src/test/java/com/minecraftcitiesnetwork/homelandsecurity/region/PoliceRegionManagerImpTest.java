package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.sk89q.worldguard.protection.flags.Flag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import org.assertj.core.api.Assertions;
import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class PoliceRegionManagerImpTest {

    private static final UUID WORLD_ID = UUID.fromString("6f1c2b0e-7a41-4c52-9d0e-3b8a5c1d2e77");

    private static PoliceRegionsSettings named(String processingRoomJailFlag) {
        return new PoliceRegionsSettings("", "", "", processingRoomJailFlag, "", "", "", "");
    }

    @Test
    @DisplayName("a reloaded config is what the next region load reads")
    void aReloadedConfigReachesTheNextLoad() {
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(WORLD_ID);
        Mockito.when(world.getName()).thenReturn("world");
        Region region = Mockito.mock(Region.class);
        Mockito.when(region.identifier()).thenReturn("front-desk");
        Mockito.when(region.worldUniqueIdentifier()).thenReturn(WORLD_ID);
        Flag<?> flag = Mockito.mock(Flag.class);
        Mockito.when(flag.getName()).thenReturn("desk-jail");
        RegionService regions = Mockito.mock(RegionService.class);
        Mockito.when(regions.getRegionsIn(world)).thenReturn(List.of(region));
        Mockito.when(regions.getFlags("front-desk", world)).thenReturn(Map.of(flag, "some-jail"));
        AtomicReference<PoliceRegionsSettings> config = new AtomicReference<>(named("other-flag"));
        PoliceRegionManagerImp manager = new PoliceRegionManagerImp(regions, config::get, Loggers.quiet("PoliceRegionManagerImpTest"),
                () -> Mockito.mock(PoliceRegionFlagRegistry.class));

        manager.loadRegions(world);
        Assertions.assertThat(manager.getPoliceRegions(PoliceFlagType.PROCESSING_ROOM_JAIL)).isEmpty();

        config.set(named("desk-jail"));
        manager.loadRegions(world);
        Assertions.assertThat(manager.getPoliceRegions(PoliceFlagType.PROCESSING_ROOM_JAIL)).containsExactly(region);

        config.set(named("other-flag"));
        manager.loadRegions(world);
        Assertions.assertThat(manager.getPoliceRegions(PoliceFlagType.PROCESSING_ROOM_JAIL)).isEmpty();
    }
}
