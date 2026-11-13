package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator.MurderPerpetratorImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.victim.MurderVictimImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * Which cases name a player, and in what role, read from the manager's per-player indexes over
 * cases built from the production classes.
 */
class CaseFindInvolvingTest {

    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);

    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp cases = new InvestigationManagerImp(
            mock(InvestigationPersistenceService.class), mock(HomelandSecurity.class));

    /** Alice died. Bob did it. Carl holds the case. */
    private final Investigation<?, ?> aliceDied = add(caseOf(ALICE, List.of(BOB), CARL));
    /** Bob died. Alice did it. Nobody holds it. */
    private final Investigation<?, ?> bobDied = add(caseOf(BOB, List.of(ALICE), null));
    /** Carl died. Alice and Bob did it. Alice holds the case. */
    private final Investigation<?, ?> carlDied = add(caseOf(CARL, List.of(ALICE, BOB), ALICE));
    /** Dana died. Carl did it. Dana is the only one it names, and nobody else is in it. */
    private final Investigation<?, ?> danaDied = add(caseOf(DANA, List.of(CARL), null));

    CaseFindInvolvingTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
    }

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void aPlayersCasesAreTheOnesNamingThemInAnyRole() {
        assertThat(CaseFind.involving(cases, ALICE)).extracting(CaseFind.Entry::item)
                .containsExactlyInAnyOrder(aliceDied, bobDied, carlDied);
    }

    @Test
    void eachCaseCarriesEveryRoleItNamesThemIn() {
        for (CaseFind.Entry<Investigation<?, ?>> entry : CaseFind.involving(cases, ALICE)) {
            if (entry.item() == aliceDied) {
                assertThat(entry.roles()).containsExactly(CaseRole.VICTIM);
            } else if (entry.item() == bobDied) {
                assertThat(entry.roles()).containsExactly(CaseRole.SUSPECT);
            } else {
                assertThat(entry.roles()).containsExactlyInAnyOrder(CaseRole.SUSPECT, CaseRole.DETECTIVE);
            }
        }
    }

    @Test
    void aCaseNamingThemTwiceIsListedOnce() {
        assertThat(CaseFind.involving(cases, CARL)).extracting(CaseFind.Entry::item)
                .containsExactlyInAnyOrder(aliceDied, carlDied, danaDied)
                .doesNotHaveDuplicates();
    }

    @Test
    void aPlayerInNoCaseHasNone() {
        assertThat(CaseFind.involving(cases, UUID.nameUUIDFromBytes("nobody".getBytes()))).isEmpty();
    }

    @Test
    void aCaseThatNamesNobodyElseIsNotFoundThroughThem() {
        assertThat(CaseFind.involving(cases, DANA)).extracting(CaseFind.Entry::item).containsExactly(danaDied);
        assertThat(CaseFind.involving(cases, BOB)).extracting(CaseFind.Entry::item)
                .doesNotContain(danaDied);
    }

    private Investigation<?, ?> add(MurderInvestigationImp investigation) {
        cases.addInvestigation(investigation, false);
        return investigation;
    }

    private static MurderInvestigationImp caseOf(UUID victim, List<UUID> suspects, UUID detective) {
        List<MurderPerpetrator> perpetrators = suspects.stream()
                .<MurderPerpetrator>map(id -> new MurderPerpetratorImp(id, location(), List.of())).toList();
        List<DetectiveDto> detectives = detective == null
                ? List.of()
                : Arrays.asList(new DetectiveDtoImp(detective, 0));
        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> corpse = mock(Corpse.class);
        when(corpse.getUniqueIdentifier()).thenReturn(UUID.randomUUID());
        MurderVictimImp murdered = new MurderVictimImp(victim, location(), corpse, DeathCause.MELEE,
                List.of());
        return new MurderInvestigationImp(UUID.randomUUID(), murdered, perpetrators, location(),
                Component.text("Test case"), InvestigationStatus.OPEN, false, List.of(), corpse,
                mock(FightDto.class), detectives);
    }

    private static Location location() {
        return new Location(null, 0, 64, 0);
    }
}
