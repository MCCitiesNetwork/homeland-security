package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.UUID;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.fixtures.PluginStub;
import net.democracycraft.homelandSecurity.internal.data.LocationDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.CorpseCluesModule;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.plugin.java.JavaPlugin;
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

    private static DatabaseBootstrap bootstrap;
    private static final CorpseCluesModule CORPSES = new CorpseCluesModule();

    @BeforeAll
    static void createTables() {
        JavaPlugin stub = PluginStub.create();
        MySQLManager manager = MySQLManager.create(
                stub,
                MYSQL.getHost(),
                MYSQL.getFirstMappedPort(),
                MYSQL.getDatabaseName(),
                MYSQL.getUsername(),
                MYSQL.getPassword(),
                false);
        manager.connect();

        HomelandSecurity plugin = mock(HomelandSecurity.class);
        when(plugin.getMySQLManager()).thenReturn(manager);
        when(plugin.getComponentLogger()).thenReturn(ComponentLogger.logger("HomelandSecurityTest"));

        bootstrap = new DatabaseBootstrap(plugin);
        bootstrap.loadTables().join();
    }

    @Test
    @DisplayName("a player corpse keeps its name and skin through a save and load")
    void aPlayerCorpseKeepsItsNameAndSkin() {
        SkinDto skin = SkinDto.of("texture-value-from-the-moment-of-death", "signature-of-that-texture");

        PlayerCorpseDto loaded = roundTrip(skin);

        assertThat(loaded.keyedDescribable().describable().namePlainText()).isEqualTo("Bob");
        assertThat(loaded.skin()).isNotNull();
        assertThat(loaded.skin().value()).isEqualTo(skin.value());
        assertThat(loaded.skin().signature()).isEqualTo(skin.signature());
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
        SkinDto skin = SkinDto.of("texture-value-found-on-a-later-boot", "signature-found-with-it");

        CORPSES.saveSkinAsync(corpse.getUniqueIdentifier(), skin, bootstrap).join();
        PlayerCorpseDto loaded = load(investigationId);

        assertThat(loaded.skin()).isNotNull();
        assertThat(loaded.skin().value()).isEqualTo(skin.value());
        assertThat(loaded.skin().signature()).isEqualTo(skin.signature());
        assertThat(loaded.keyedDescribable().describable().namePlainText()).isEqualTo("Bob");
        assertThat(loaded.getTimeOfDeath().toEpochMilliUtc()).isEqualTo(DIED_AT);
    }

    private static PlayerCorpseDto roundTrip(SkinDto skin) {
        UUID investigationId = openCase();
        save(investigationId, skin);
        return load(investigationId);
    }

    private static PlayerCorpseDto save(UUID investigationId, SkinDto skin) {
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
        CORPSES.saveAsync(investigation, bootstrap).join();
        return corpse;
    }

    private static PlayerCorpseDto load(UUID investigationId) {
        MurderInvestigationDtoBuilder builder = mock(MurderInvestigationDtoBuilder.class);
        CORPSES.loadAsync(Map.of(investigationId, builder), bootstrap).join();

        ArgumentCaptor<CorpseDto> loaded = ArgumentCaptor.forClass(CorpseDto.class);
        verify(builder).corpse(loaded.capture());
        return (PlayerCorpseDto) loaded.getValue();
    }

    private static UUID openCase() {
        UUID investigationId = UUID.randomUUID();
        bootstrap.getInvestigationDaoRepository().saveAsync(InvestigationDaoImpl.builder()
                .uniqueIdentifier(investigationId)
                .titlePlainText("Bob Murder")
                .status("REPORTED")
                .createdAtEpochMs(DIED_AT)
                .investigationType("MURDER")
                .build()).join();
        return investigationId;
    }
}
