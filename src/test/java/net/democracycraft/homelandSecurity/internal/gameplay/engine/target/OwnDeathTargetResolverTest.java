package net.democracycraft.homelandSecurity.internal.gameplay.engine.target;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.fixtures.Players;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.internal.data.config.emergency.EmergencyTargetingConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.junit.jupiter.api.Test;

/**
 * Who may call in their own death with {@code /911}, driven through the resolver's own death,
 * respawn and quit handlers.
 */
class OwnDeathTargetResolverTest {

    private final UUID victimId = Players.ALICE;
    private final UUID caseId = Players.named("case");

    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    private final InvestigationManagerImp manager = mock(InvestigationManagerImp.class);
    private final Investigation<?, ?> investigation = mock(Investigation.class);
    private final Player victim = mock(Player.class);
    private final OwnDeathTargetResolver resolver = new OwnDeathTargetResolver(plugin);

    OwnDeathTargetResolverTest() {
        when(plugin.getInvestigationManager()).thenReturn(manager);
        when(plugin.getEmergencyTargetingConfig()).thenReturn(new EmergencyTargetingConfig(20, 1, 120));
        doReturn(investigation).when(manager).getInvestigation(caseId);
        when(victim.getUniqueId()).thenReturn(victimId);
        when(investigation.getStatus()).thenReturn(InvestigationStatus.NOT_REPORTED);
    }

    @Test
    void aVictimCallsInTheirOwnDeathAfterRespawning() {
        die();
        resolver.caseOpened(victimId, caseId);
        respawn();

        assertThat(resolver.resolve(victim)).containsSame(investigation);
    }

    @Test
    void aBodyAlreadyReportedIsStillTheVictimsToCallIn() {
        die();
        resolver.caseOpened(victimId, caseId);
        respawn();
        // Somebody standing over the body clicked it, which files the report.
        when(investigation.getStatus()).thenReturn(InvestigationStatus.REPORTED);

        // Handed on so EmergencyManager says it is already reported, not "no body in view".
        assertThat(resolver.resolve(victim)).containsSame(investigation);
        assertThat(resolver.hasMissedWindow(victim)).isFalse();
    }

    @Test
    void quittingDoesNotForgetTheDeath() {
        // Rejoining is a way off the death screen, with the offer to report already in chat.
        assertThat(OwnDeathTargetResolver.class.getMethods())
                .filteredOn(method -> method.isAnnotationPresent(EventHandler.class))
                .flatExtracting(method -> List.of(method.getParameterTypes()))
                .doesNotContain(PlayerQuitEvent.class);
    }

    @Test
    void nobodyElsesDeathIsTheirsToCallIn() {
        respawn();
        resolver.caseOpened(victimId, caseId);

        assertThat(resolver.resolve(victim)).isEmpty();
    }

    private void die() {
        PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(victim);
        resolver.onPlayerDeath(death);
    }

    private void respawn() {
        PlayerRespawnEvent respawn = mock(PlayerRespawnEvent.class);
        when(respawn.getPlayer()).thenReturn(victim);
        resolver.onPlayerRespawn(respawn);
    }
}
