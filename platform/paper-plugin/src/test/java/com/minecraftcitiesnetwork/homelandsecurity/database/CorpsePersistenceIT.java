package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import java.util.Map;
import java.util.UUID;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.CorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.CorpseCluesModule;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Player corpses in a real MySQL.
 * <p>
 * A corpse keeps the name and skin its player died with, so that after a restart the body still
 * looks like them without asking the network. Lose either on the way through the database and every
 * body reads "Unknown" in the default skin whenever the lookup service cannot be reached.
 */
@Testcontainers
class CorpsePersistenceIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long DIED_AT = 1_712_345_678_000L;

    private static HomelandDatabase database;
    private static CorpseCluesModule corpses;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MARIADB);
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

        Assertions.assertThat(loaded.keyedDescribable().describable().namePlainText()).isEqualTo("Bob");
        Assertions.assertThat(loaded.skin()).isPresent();
        Assertions.assertThat(loaded.skin().orElseThrow().getValue()).isEqualTo(skin.getValue());
        Assertions.assertThat(loaded.skin().orElseThrow().getSignature()).isEqualTo(skin.getSignature());
        Assertions.assertThat(loaded.entityUniqueIdentifier()).isEqualTo(Players.BOB);
        Assertions.assertThat(loaded.timeOfDeath().toEpochMilliUtc()).isEqualTo(DIED_AT);
    }

    @Test
    @DisplayName("a player corpse saved without a skin loads without one, so its skin is looked up")
    void aCorpseWithoutASkinLoadsWithoutOne() {
        Assertions.assertThat(roundTrip(null).skin()).isEmpty();
    }

    @Test
    @DisplayName("a skin looked up for a corpse saved without one is written back to its row")
    void aLookedUpSkinIsWrittenBack() {
        UUID investigationId = openCase();
        PlayerCorpseDto corpse = save(investigationId, null);
        ProfileProperty skin = new ProfileProperty("textures", "texture-value-found-on-a-later-boot", "signature-found-with-it");

        corpses.saveSkinAsync(corpse.uniqueIdentifier(), skin).join();
        PlayerCorpseDto loaded = load(investigationId);

        Assertions.assertThat(loaded.skin()).isPresent();
        Assertions.assertThat(loaded.skin().orElseThrow().getValue()).isEqualTo(skin.getValue());
        Assertions.assertThat(loaded.skin().orElseThrow().getSignature()).isEqualTo(skin.getSignature());
        Assertions.assertThat(loaded.keyedDescribable().describable().namePlainText()).isEqualTo("Bob");
        Assertions.assertThat(loaded.timeOfDeath().toEpochMilliUtc()).isEqualTo(DIED_AT);
    }

    private static PlayerCorpseDto roundTrip(ProfileProperty skin) {
        UUID investigationId = openCase();
        save(investigationId, skin);
        return load(investigationId);
    }

    private static PlayerCorpseDto save(UUID investigationId, ProfileProperty skin) {
        UUID corpseId = UUID.randomUUID();
        LocationDto location = new LocationDto(118.5D, 71.0D, -240.5D, Players.OVERWORLD);
        PlayerCorpseDto corpse = skin == null
                ? PlayerCorpseDto.of(investigationId, Players.BOB, corpseId, TimestampDto.of(DIED_AT), location, "Bob")
                : PlayerCorpseDto.of(investigationId, Players.BOB, corpseId, TimestampDto.of(DIED_AT), location, "Bob", skin);

        MurderInvestigationDto investigation = Mockito.mock(MurderInvestigationDto.class);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(investigationId);
        Mockito.when(investigation.corpse()).thenReturn(corpse);
        database.transaction(session -> corpses.save(session, investigation, StoredCaseRows.none())).join();
        return corpse;
    }

    private static PlayerCorpseDto load(UUID investigationId) {
        MurderInvestigationDtoBuilder builder = Mockito.mock(MurderInvestigationDtoBuilder.class);
        corpses.loadAsync(CaseScope.live()).join().applyTo(Map.of(investigationId, builder));

        ArgumentCaptor<CorpseDto> loaded = ArgumentCaptor.forClass(CorpseDto.class);
        Mockito.verify(builder).corpse(loaded.capture());
        return (PlayerCorpseDto) loaded.getValue();
    }

    private static UUID openCase() {
        UUID investigationId = UUID.randomUUID();
        database.update(InvestigationMapper.class, mapper -> mapper.upsert(new InvestigationEntity(
                "Bob Murder", "REPORTED", DIED_AT, "MURDER", investigationId))).join();
        return investigationId;
    }
}
