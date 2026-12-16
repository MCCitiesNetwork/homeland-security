package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;
import org.assertj.core.api.Assertions;
import org.bukkit.Material;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ShippedConfigs;

/**
 * What an operator writes that nothing shipped can fill: a driven clue of their own, a webhook of
 * their own, and a key written with nothing after it whose type has no empty value.
 */
class OperatorWrittenConfigTest {

    private static final String CLUE = "game-config/driven-clues/tooth.yml";
    private static final String WEBHOOKS = "game-config/notification-config/discord-webhooks-config.yml";

    @TempDir
    Path dataFolder;

    private final List<String> warnings = new ArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();
    private BundledYaml files;

    @BeforeEach
    void setUp() {
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        files = ShippedConfigs.files(dataFolder);
    }

    private void write(String resourcePath, String text) throws IOException {
        Path file = dataFolder.resolve(resourcePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private DrivenItemClueSettings clue(String text) throws IOException {
        write(CLUE, text);
        return ConfigManager.readOwn(files, logger, CLUE, DrivenItemClueSettings.class);
    }

    @Test
    @DisplayName("a Nexo clue of the operator's reads, but is refused as a clue: a clue's item never comes from Nexo")
    void aNexoClueIsRefusedAsAClue() throws IOException {
        DrivenItemClueSettings settings = clue("""
                nexo-identifier: 'tooth'
                enchanted: false
                trigger-attack-type: 'UNARMED'
                namespace: 'driven-clues'
                key: 'tooth'
                """);

        Assertions.assertThat(settings.itemMaterial()).isEmpty();
        Assertions.assertThat(settings.itemNameMiniMessage()).isEmpty();
        DrivenItemClueDtoImp dto = DrivenItemClueDtoImp.of(settings);
        Assertions.assertThat(dto.nexoIdentifier()).contains("tooth");
        Assertions.assertThatThrownBy(dto::toDrivenItemClue)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'nexo-identifier' is set")
                .hasMessageContaining("write 'item-material'");
    }

    @Test
    @DisplayName("a clue of the operator's with no lore, model data, trigger materials or Nexo id reads them as empty")
    void aClueMissingItsListsReads() throws IOException {
        DrivenItemClueSettings settings = clue("""
                item-material: 'QUARTZ'
                item-name-mini-message: '<white>Tooth'
                enchanted: false
                trigger-attack-type: 'UNARMED'
                namespace: 'driven-clues'
                key: 'tooth'
                name-mini-message: 'tooth'
                description-mini-message: 'A tooth'
                """);

        Assertions.assertThat(settings.itemLoreMiniMessage()).isEmpty();
        Assertions.assertThat(settings.customModelDataComponentStrings()).isEmpty();
        Assertions.assertThat(settings.triggerMaterials()).isEmpty();
        Assertions.assertThat(settings.nexoIdentifier()).isEmpty();
        Assertions.assertThat(DrivenItemClueDtoImp.of(settings).toDrivenItemClue().material()).isEqualTo(Material.QUARTZ);
        Assertions.assertThat(settings.enchanted()).as("a switch the file lacks reads as false, as it always has").isFalse();
        Assertions.assertThat(warnings).isEmpty();
    }

    @Test
    @DisplayName("a clue with no key, namespace or attack type is refused, naming the key and what to write")
    void aClueWithNoKeyIsRefused() throws IOException {
        DrivenItemClueSettings noKey = clue("item-material: 'QUARTZ'\nitem-name-mini-message: 'Tooth'\nenchanted: false\n"
                + "trigger-attack-type: 'UNARMED'\nnamespace: 'driven-clues'\n");
        Assertions.assertThatThrownBy(() -> DrivenItemClueDtoImp.of(noKey))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'key' is blank or missing. Write");

        DrivenItemClueSettings noAttack = clue("item-material: 'QUARTZ'\nitem-name-mini-message: 'Tooth'\nenchanted: false\n"
                + "trigger-attack-type:\nnamespace: 'driven-clues'\nkey: 'tooth'\n");
        Assertions.assertThatThrownBy(() -> DrivenItemClueDtoImp.of(noAttack))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'trigger-attack-type'");

        DrivenItemClueSettings plainWithoutMaterial = clue("item-name-mini-message: 'Tooth'\nenchanted: false\n"
                + "trigger-attack-type: 'UNARMED'\nnamespace: 'driven-clues'\nkey: 'tooth'\n");
        Assertions.assertThatThrownBy(() -> DrivenItemClueDtoImp.of(plainWithoutMaterial))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("item-material");
    }

    @Test
    @DisplayName("in a file nothing ships, a switch written with nothing after it reads as false, with one warning naming it")
    void anOwnFilesBlankSwitchReadsAsFalse() throws IOException {
        DrivenItemClueSettings settings = clue("item-material: 'QUARTZ'\nitem-name-mini-message: 'Tooth'\nenchanted:\n"
                + "trigger-attack-type: 'UNARMED'\nnamespace: 'n'\nkey: 'k'\n");

        Assertions.assertThat(settings.enchanted()).isFalse();
        Assertions.assertThat(warnings).singleElement().asString()
                .contains(CLUE, "'enchanted' is written with nothing after it", "Write true or false");
    }

    @Test
    @DisplayName("a number written with nothing after it takes the shipped value, with a warning naming it")
    void aBareNumberTakesTheShippedValue() throws IOException {
        String resource = "game-config/menu-config/jail/jail-confirm-menu.yml";
        write(resource, "minutes-per-wanted-point:\n");

        JailConfirmMenuSettings settings = ConfigManager.readNow(files, logger, resource, JailConfirmMenuSettings.class);

        Assertions.assertThat(settings.minutesPerWantedPoint()).isEqualTo(15);
        Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                .contains("'minutes-per-wanted-point' is not set. Using the shipped value '15'"));
    }

    @Test
    @DisplayName("a negative longest jail time is a mistake, not 'no limit': it takes the shipped value, with a warning naming it")
    void aNegativeLimitTakesTheShippedValue() throws IOException {
        String resource = "game-config/jailing-config.yml";
        write(resource, "max-jail-time-hours: -1\n");

        JailingSettings settings = ConfigManager.readNow(files, logger, resource, JailingSettings.class);

        Assertions.assertThat(settings.maxJailTimeHours()).isEqualTo(72);
        Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                .contains("'max-jail-time-hours' is set to '-1'", "below 0", "Using the shipped value '72'"));

        warnings.clear();
        write(resource, "max-jail-time-hours: 0\n");
        Assertions.assertThat(ConfigManager.readNow(files, logger, resource, JailingSettings.class).maxJailTimeHours())
                .as("0 is the switch for no limit, and is kept").isZero();
        Assertions.assertThat(warnings).noneSatisfy(line -> Assertions.assertThat(line).contains("max-jail-time-hours"));
    }

    @Test
    @DisplayName("a webhook that is not a section, is written with nothing under it, or lacks a value in a flow map is left out and said so")
    void aMalformedWebhookIsLeftOutAndSaidWhy() throws IOException {
        write(WEBHOOKS, """
                webhooks:
                  number: 5
                  text: 'https://discord.com/api/webhooks/1/abc'
                  empty:
                  flow: {url: , events: [case-solved]}
                  kept:
                    url: 'https://discord.com/api/webhooks/2/def'
                    events: [case-solved]
                """);

        DiscordWebhookSettings settings = ConfigManager.readNow(files, logger, WEBHOOKS, DiscordWebhookSettings.class);

        Assertions.assertThat(settings.webhooks()).containsOnlyKeys("kept");
        Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                .contains("'webhooks.number' is left out, because it is not a section"));
        Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                .contains("'webhooks.text' is left out, because it is not a section"));
        Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                .contains("'webhooks.empty' is written with nothing under it"));
        Assertions.assertThat(warnings).anySatisfy(line -> Assertions.assertThat(line)
                .contains("'webhooks.flow' is left out, because it has no value for 'url'"));
    }

    @Test
    @DisplayName("a blank mysql user is the shipped one, as a blank host is; a blank password stays blank")
    void aBlankUserIsTheShippedOne() throws IOException {
        write("config.yml", "mysql:\n  enabled: true\n  host:\n  user:\n  password:\n");

        PluginSettings settings = ConfigManager.readNow(files, logger, "config.yml", PluginSettings.class);

        Assertions.assertThat(settings.mysql().host()).isEqualTo("localhost");
        Assertions.assertThat(settings.mysql().user()).isEqualTo("root");
        Assertions.assertThat(settings.mysql().password()).isEmpty();
    }

    @Test
    @DisplayName("a bail-config.yml still holding the removed currency-symbol and amount-decimals keys reads, with no warning")
    void aLeftoverBailKeyIsIgnored() throws IOException {
        write("game-config/bail-config.yml", "enabled: true\nrate-per-minute: 3.33\nminimum-bail: 5.0\n"
                + "currency-symbol: '$'\namount-decimals: 1\n");

        BailSettings settings = ConfigManager.readNow(files, logger, "game-config/bail-config.yml", BailSettings.class);

        Assertions.assertThat(settings).isEqualTo(new BailSettings(true, 3.33, 5.0));
        Assertions.assertThat(warnings).isEmpty();
    }

    @Test
    @DisplayName("a minimum-bail written as .nan reads as a number that is not one, which the bail service refuses to price")
    void aNotANumberMinimumIsReadAsWritten() throws IOException {
        write("game-config/bail-config.yml", "enabled: true\nrate-per-minute: 3.33\nminimum-bail: .nan\n");

        BailSettings settings = ConfigManager.readNow(files, logger, "game-config/bail-config.yml", BailSettings.class);

        Assertions.assertThat(settings.minimumBail()).isNaN();
    }
}
