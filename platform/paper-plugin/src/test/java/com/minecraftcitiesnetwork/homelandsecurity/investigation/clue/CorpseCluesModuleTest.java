package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A player corpse row whose owner column is NULL, which the table allows and nothing writes. The
 * case it belongs to gets no corpse, so its builder is incomplete and the boot counts it as a
 * failed build and logs it, instead of loading a corpse with no owner.
 */
class CorpseCluesModuleTest {

    private static final UUID INVESTIGATION = UUID.fromString("0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");

    private static PlayerCorpseClueEntity row(UUID owner) {
        return row(UUID.fromString("11111111-2222-3333-4444-555555555555"), owner);
    }

    private static PlayerCorpseClueEntity row(UUID clue, UUID owner) {
        return new PlayerCorpseClueEntity("corpse", "homelandsecurity", "Bob", "A body", INVESTIGATION,
                clue, "PLAYER_CORPSE", Players.OVERWORLD,
                1.5, 64.0, -2.5, 0f, 0f, owner, 1_735_689_601_000L, null, null);
    }

    private static MurderInvestigationDtoBuilder load(PlayerCorpseClueEntity... rows) {
        MurderInvestigationDtoBuilder builder = Mockito.spy(new MurderInvestigationDtoBuilder());
        new CorpseCluesModule(Mockito.mock(HomelandDatabase.class))
                .loaded(List.of(rows), List.of())
                .applyTo(Map.of(INVESTIGATION, builder));
        return builder;
    }

    @Test
    @DisplayName("a corpse row with an owner gives the case its corpse")
    void anOwnedRowGivesTheCaseACorpse() {
        MurderInvestigationDtoBuilder builder = load(row(Players.BOB));

        Mockito.verify(builder).corpse(Mockito.any());
    }

    @Test
    @DisplayName("a corpse row with no owner gives the case no corpse, so its builder stays incomplete")
    void aRowWithNoOwnerGivesTheCaseNoCorpse() {
        MurderInvestigationDtoBuilder builder = load(row(null));

        Mockito.verify(builder, Mockito.never()).corpse(Mockito.any());
        Assertions.assertThat(builder.isComplete()).isFalse();
    }

    @Test
    @DisplayName("a row with no owner listed first does not hide the case's good row")
    void aRowWithNoOwnerDoesNotHideAGoodOne() {
        MurderInvestigationDtoBuilder builder = load(
                row(UUID.fromString("22222222-3333-4444-5555-666666666666"), null),
                row(Players.BOB));

        Mockito.verify(builder).corpse(Mockito.argThat(corpse -> corpse instanceof PlayerCorpseDto player
                && Players.BOB.equals(player.entityUniqueIdentifier())));
    }

    @Test
    @DisplayName("a case whose rows all have no owner still gets no corpse")
    void aCaseWithOnlyOwnerlessRowsGetsNoCorpse() {
        MurderInvestigationDtoBuilder builder = load(
                row(UUID.fromString("22222222-3333-4444-5555-666666666666"), null),
                row(null));

        Mockito.verify(builder, Mockito.never()).corpse(Mockito.any());
        Assertions.assertThat(builder.isComplete()).isFalse();
    }
}
