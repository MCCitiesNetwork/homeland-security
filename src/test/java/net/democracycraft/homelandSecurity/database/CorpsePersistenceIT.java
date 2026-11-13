package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.UUID;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.data.LocationDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.StoredCaseRows;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.CorpseCluesModule;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Player corpses in a real MySQL.
 * <p>
 * A corpse keeps the name and skin its player died with, so that after a restart the body still
 * looks like them without asking the network. Lose either on the way through the database and every
 * body reads "Unknown" in the default skin whenever the lookup service cannot be reached.
 */
@Testcontainers(disabledWithoutDocker = true)
class CorpsePersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long DIED_AT = 1_712_345_678_000L;

    private static HomelandDatabase database;
    private static CorpseCluesModule corpses;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MYSQL);
        corpses = new CorpseCluesModule(database);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    @Test
    @DisplayName("a player corpse keeps its name and skin through a save and load")
    void aPlayerCorpseKeepsItsNameAndSkin() {
        ProfileProperty skin = new ProfileProperty("textures", "texture-value-from-the-moment-of-death", "signature-of-that-texture");

        PlayerCorpseDto loaded = roundTrip(skin);

        assertThat(loaded.keyedDescribable().describable().namePlainText()).isEqualTo("Bob");
        assertThat(loaded.skin()).isNotNull();
        assertThat(loaded.skin().getValue()).isEqualTo(skin.getValue());
        assertThat(loaded.skin().getSignature()).isEqualTo(skin.getSignature());
        assertThat(loaded.getEntityUniqueIdentifier()).isEqualTo(BOB);
        assertThat(loaded.getTimeOfDeath().toEpochMilliUtc()).isEqualTo(DIED_AT);
    }

    @Test
    @DisplayName("a player corpse saved without a skin loads without one, so its skin is looked up")
    void aCorpseWithoutASkinLoadsWithoutOne() {
        assertThat(roundTrip(null).skin()).isNull();
    }

    @Test
    @DisplayName("a skin looked up for a corpse saved without one is written back to its row")
    void aLookedUpSkinIsWrittenBack() {
        UUID investigationId = openCase();
        PlayerCorpseDto corpse = save(investigationId, null);
        ProfileProperty skin = new ProfileProperty("textures", "texture-value-found-on-a-later-boot", "signature-found-with-it");

        corpses.saveSkinAsync(corpse.getUniqueIdentifier(), skin).join();
        PlayerCorpseDto loaded = load(investigationId);

        assertThat(loaded.skin()).isNotNull();
        assertThat(loaded.skin().getValue()).isEqualTo(skin.getValue());
        assertThat(loaded.skin().getSignature()).isEqualTo(skin.getSignature());
        assertThat(loaded.keyedDescribable().describable().namePlainText()).isEqualTo("Bob");
        assertThat(loaded.getTimeOfDeath().toEpochMilliUtc()).isEqualTo(DIED_AT);
    }

    private static PlayerCorpseDto roundTrip(ProfileProperty skin) {
        UUID investigationId = openCase();
        save(investigationId, skin);
        return load(investigationId);
    }

    private static PlayerCorpseDto save(UUID investigationId, ProfileProperty skin) {
        PlayerCorpseDto corpse = PlayerCorpseDto.of(
                investigationId,
                BOB,
                UUID.randomUUID(),
                TimestampDto.of(DIED_AT),
                new LocationDtoImp(118.5D, 71.0D, -240.5D, OVERWORLD),
                "Bob",
                skin);

        MurderInvestigationDto investigation = mock(MurderInvestigationDto.class);
        when(investigation.uniqueIdentifier()).thenReturn(investigationId);
        when(investigation.corpse()).thenReturn(corpse);
        database.transaction(session -> corpses.save(session, investigation, StoredCaseRows.none())).join();
        return corpse;
    }

    private static PlayerCorpseDto load(UUID investigationId) {
        MurderInvestigationDtoBuilder builder = mock(MurderInvestigationDtoBuilder.class);
        corpses.loadAsync(CaseScope.live()).join().applyTo(Map.of(investigationId, builder));

        ArgumentCaptor<CorpseDto> loaded = ArgumentCaptor.forClass(CorpseDto.class);
        verify(builder).corpse(loaded.capture());
        return (PlayerCorpseDto) loaded.getValue();
    }

    private static UUID openCase() {
        UUID investigationId = UUID.randomUUID();
        database.update(InvestigationMapper.class, mapper -> mapper.upsert(new InvestigationRow(
                "Bob Murder", "REPORTED", DIED_AT, "MURDER", investigationId))).join();
        return investigationId;
    }
}
