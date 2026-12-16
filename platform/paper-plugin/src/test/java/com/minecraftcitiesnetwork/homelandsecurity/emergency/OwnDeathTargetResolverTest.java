package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;

/**
 * Who may call in their own death with {@code /911}, driven through {@code playerDied},
 * {@code playerRespawned} and the {@code OwnDeathListener} quit handler.
 */
class OwnDeathTargetResolverTest {

    private final UUID victimId = Players.ALICE;
    private final UUID caseId = Players.named("case");

    private final HomelandSecurity plugin = Plugins.mock();
    private final InvestigationManager manager = Mockito.mock(InvestigationManager.class);
    private final Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
    private final Player victim = Mockito.mock(Player.class);
    private final OwnDeathTargetResolver resolver = new OwnDeathTargetResolver(() -> manager, plugin::emergencyTargetingConfig);

    OwnDeathTargetResolverTest() {
        Mockito.when(plugin.emergencyTargetingConfig()).thenReturn(new EmergencyTargetingSettings(20, 1, 120));
        Mockito.doReturn(Optional.of(investigation)).when(manager).getInvestigation(caseId);
        Mockito.when(victim.getUniqueId()).thenReturn(victimId);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.NOT_REPORTED);
    }

    @Test
    void aVictimCallsInTheirOwnDeathAfterRespawning() {
        die();
        resolver.caseOpened(victimId, caseId);
        respawn();

        Assertions.assertThat(resolver.resolve(victim)).containsSame(investigation);
    }

    @Test
    void aBodyAlreadyReportedIsStillTheVictimsToCallIn() {
        die();
        resolver.caseOpened(victimId, caseId);
        respawn();
        // Somebody standing over the body clicked it, which files the report.
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.REPORTED);

        // Handed on so EmergencyManager says it is already reported, not "no body in view".
        Assertions.assertThat(resolver.resolve(victim)).containsSame(investigation);
        Assertions.assertThat(resolver.hasMissedWindow(victim)).isFalse();
    }

    @Test
    void quittingDoesNotForgetTheDeath() {
        // Rejoining is a way off the death screen, with the offer to report already in chat.
        Assertions.assertThat(OwnDeathListener.class.getMethods())
                .filteredOn(method -> method.isAnnotationPresent(EventHandler.class))
                .flatExtracting(method -> List.of(method.getParameterTypes()))
                .doesNotContain(PlayerQuitEvent.class);
    }

    @Test
    void nobodyElsesDeathIsTheirsToCallIn() {
        respawn();
        resolver.caseOpened(victimId, caseId);

        Assertions.assertThat(resolver.resolve(victim)).isEmpty();
    }

    private void die() {
        resolver.playerDied(victimId);
    }

    private void respawn() {
        resolver.playerRespawned(victimId);
    }
}
