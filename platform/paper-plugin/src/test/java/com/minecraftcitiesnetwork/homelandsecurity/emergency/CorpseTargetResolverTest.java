package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** The body a {@code /911} names is found with the targeting settings as they stand when it is typed. */
class CorpseTargetResolverTest {

    private final World world = Mockito.mock(World.class);
    private final Player caller = Mockito.mock(Player.class);
    private final InvestigationManager manager = Mockito.mock(InvestigationManager.class);
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    private final AtomicReference<EmergencyTargetingSettings> settings = new AtomicReference<>();
    private final CorpseTargetResolver resolver = new CorpseTargetResolver(() -> manager, settings::get);

    CorpseTargetResolverTest() {
        // Looking straight along +Z from the origin, at a body twelve blocks ahead.
        Mockito.when(caller.getEyeLocation()).thenReturn(new Location(world, 0, 0, 0, 0, 0));
        Corpse<?> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.location()).thenReturn(new Location(world, 0, 0, 12));
        Mockito.doReturn(corpse).when(investigation).corpse();
        Mockito.when(manager.getInvestigationsByType(MurderInvestigation.class)).thenReturn(List.of(investigation));
    }

    @Test
    void aReloadedMaxDistanceIsUsedByTheNextCall() {
        settings.set(new EmergencyTargetingSettings(8, 1, 120));
        Assertions.assertThat(resolver.resolve(caller)).as("twelve blocks is past a max-distance of eight").isEmpty();

        settings.set(new EmergencyTargetingSettings(20, 1, 120));
        Assertions.assertThat(resolver.resolve(caller)).as("the same resolver, after /hs reload set twenty").containsSame(investigation);
    }

    @Test
    void aReloadedCorpseRadiusIsUsedByTheNextCall() {
        Mockito.when(caller.getEyeLocation()).thenReturn(new Location(world, 2, 0, 0, 0, 0));
        settings.set(new EmergencyTargetingSettings(20, 1, 120));
        Assertions.assertThat(resolver.resolve(caller)).as("two blocks to the side is outside a radius of one").isEmpty();

        settings.set(new EmergencyTargetingSettings(20, 3, 120));
        Assertions.assertThat(resolver.resolve(caller)).as("and inside a radius of three").containsSame(investigation);
    }
}
