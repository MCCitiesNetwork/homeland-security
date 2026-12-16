package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.MurderPerpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.role.perpetrator.MurderPerpetratorImp;
import com.minecraftcitiesnetwork.homelandsecurity.role.victim.MurderVictimImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseRole;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.DetectiveDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationPersistenceService;

/**
 * Which cases name a player, and in what role, read from the manager's per-player indexes over
 * cases built from the production classes.
 */
class CaseFindInvolvingTest {

    /** A plugin nothing was stubbed on, for code that only needs to be handed one. */
    private static final HomelandSecurity UNUSED_PLUGIN = Plugins.mock();

    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);

    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp cases = new InvestigationManagerImp(
            Mockito.mock(InvestigationPersistenceService.class), UNUSED_PLUGIN);

    /** Alice died. Bob did it. Carl holds the case. */
    private final Investigation<?, ?> aliceDied = add(caseOf(Players.ALICE, List.of(Players.BOB), Players.CARL));
    /** Bob died. Alice did it. Nobody holds it. */
    private final Investigation<?, ?> bobDied = add(caseOf(Players.BOB, List.of(Players.ALICE), null));
    /** Carl died. Alice and Bob did it. Alice holds the case. */
    private final Investigation<?, ?> carlDied = add(caseOf(Players.CARL, List.of(Players.ALICE, Players.BOB), Players.ALICE));
    /** Dana died. Carl did it. Dana is the only one it names, and nobody else is in it. */
    private final Investigation<?, ?> danaDied = add(caseOf(Players.DANA, List.of(Players.CARL), null));

    CaseFindInvolvingTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(Mockito.mock(PluginManager.class));
    }

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void aPlayersCasesAreTheOnesNamingThemInAnyRole() {
        Assertions.assertThat(CaseFind.involving(cases, Players.ALICE)).extracting(CaseFind.Entry::item)
                .containsExactlyInAnyOrder(aliceDied, bobDied, carlDied);
    }

    @Test
    void eachCaseCarriesEveryRoleItNamesThemIn() {
        for (CaseFind.Entry<Investigation<?, ?>> entry : CaseFind.involving(cases, Players.ALICE)) {
            if (entry.item() == aliceDied) {
                Assertions.assertThat(entry.roles()).containsExactly(CaseRole.VICTIM);
            } else if (entry.item() == bobDied) {
                Assertions.assertThat(entry.roles()).containsExactly(CaseRole.SUSPECT);
            } else {
                Assertions.assertThat(entry.roles()).containsExactlyInAnyOrder(CaseRole.SUSPECT, CaseRole.DETECTIVE);
            }
        }
    }

    @Test
    void aCaseNamingThemTwiceIsListedOnce() {
        Assertions.assertThat(CaseFind.involving(cases, Players.CARL)).extracting(CaseFind.Entry::item)
                .containsExactlyInAnyOrder(aliceDied, carlDied, danaDied)
                .doesNotHaveDuplicates();
    }

    @Test
    void aPlayerInNoCaseHasNone() {
        Assertions.assertThat(CaseFind.involving(cases, UUID.nameUUIDFromBytes("nobody".getBytes()))).isEmpty();
    }

    @Test
    void aCaseThatNamesNobodyElseIsNotFoundThroughThem() {
        Assertions.assertThat(CaseFind.involving(cases, Players.DANA)).extracting(CaseFind.Entry::item).containsExactly(danaDied);
        Assertions.assertThat(CaseFind.involving(cases, Players.BOB)).extracting(CaseFind.Entry::item)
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
        Corpse<EntityCorpseDto> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        MurderVictimImp murdered = new MurderVictimImp(victim, location(), corpse, DeathCause.MELEE,
                List.of());
        return new MurderInvestigationImp(UUID.randomUUID(), murdered, perpetrators, location(),
                Component.text("Test case"), InvestigationStatus.OPEN, false, List.of(), corpse,
                Mockito.mock(FightDto.class), detectives);
    }

    private static Location location() {
        return new Location(null, 0, 64, 0);
    }
}
