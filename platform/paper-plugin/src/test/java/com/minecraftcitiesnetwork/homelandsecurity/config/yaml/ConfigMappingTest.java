package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.spongepowered.configurate.serialize.SerializationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.Assertions;

/**
 * A value that cannot be read is refused, one key at a time, and says what to fix.
 */
class ConfigMappingTest {

    @ConfigSerializable
    record Alarm(@Setting("alarm-seconds") int alarmSeconds, @Setting("alarm-sound") String alarmSound) {
    }

    private static final String SHIPPED = "alarm-seconds: 30\nalarm-sound: 'block.bell.use'\n";

    @Test
    @DisplayName("a word where a number goes is replaced by the shipped number, and the rest of the file still applies")
    void aBadValueFallsBackForThatKeyOnly() throws Exception {
        List<String> refusals = new ArrayList<>();
        Alarm alarm = ConfigMapping.read(
                ConfigYaml.parse("alarm-seconds: thirty\nalarm-sound: 'my.sound'\n"),
                ConfigYaml.parse(SHIPPED), Alarm.class, "game-config/alarm.yml", refusals::add);

        Assertions.assertThat(alarm).isEqualTo(new Alarm(30, "my.sound"));
        Assertions.assertThat(refusals).singleElement().asString()
                .contains("game-config/alarm.yml", "alarm-seconds", "thirty", "30");
    }

    @Test
    void aGoodFileReadsWithoutRefusals() throws Exception {
        List<String> refusals = new ArrayList<>();
        Alarm alarm = ConfigMapping.read(ConfigYaml.parse(SHIPPED), ConfigYaml.parse(SHIPPED), Alarm.class, "a.yml", refusals::add);

        Assertions.assertThat(alarm).isEqualTo(new Alarm(30, "block.bell.use"));
        Assertions.assertThat(refusals).isEmpty();
    }

    @Test
    @DisplayName("when the shipped file cannot supply the key either, the read fails: the jar is wrong, not the operator")
    void aKeyTheShippedFileCannotSupplyFails() {
        Assertions.assertThatThrownBy(() -> ConfigMapping.read(
                ConfigYaml.parse("alarm-seconds: thirty\n"),
                ConfigYaml.parse("alarm-seconds: also-wrong\n"), Alarm.class, "a.yml", _ -> { }))
                .isInstanceOf(SerializationException.class);
    }

    @ConfigSerializable
    record Gate(@Setting("gate-blocks") int gateBlocks, @Setting("gate-name") @Required @NotNull String gateName) {
    }

    @Test
    @DisplayName("a required key that neither file has fails the load, and names the key")
    void aRequiredKeyNeitherFileHasFailsLoudly() {
        Assertions.assertThatThrownBy(() -> ConfigMapping.read(
                        ConfigYaml.parse("gate-blocks: 4\n"), ConfigYaml.parse("gate-blocks: 4\n"),
                        Gate.class, "gate.yml", refusal -> { }))
                .isInstanceOf(SerializationException.class)
                .hasMessageContaining("gate-name");
    }

    @Test
    @DisplayName("a required key the operator's file lacks is read from the shipped one, never as null, and the warning names it")
    void aRequiredKeyIsNeverNull() throws Exception {
        List<String> refusals = new ArrayList<>();
        Gate gate = ConfigMapping.read(
                ConfigYaml.parse("gate-blocks: 4\n"), ConfigYaml.parse("gate-blocks: 4\ngate-name: 'North'\n"),
                Gate.class, "gate.yml", refusals::add);

        Assertions.assertThat(gate.gateName()).isEqualTo("North");
        Assertions.assertThat(refusals).singleElement().asString().contains("gate.yml", "'gate-name' is not set", "North");
    }

    /** A config type read through its fields, as the minigame configs are. */
    @ConfigSerializable
    static class Siren {
        @Setting("siren-sound")
        @Required
        private @NotNull String sirenSound = "";

        @NotNull String sirenSound() {
            return sirenSound;
        }
    }

    @Test
    @DisplayName("@Required on a field is honoured: a key neither file has fails the load and names the key")
    void aRequiredFieldNeitherFileHasFailsLoudly() throws Exception {
        Assertions.assertThatThrownBy(() -> ConfigMapping.read(ConfigYaml.parse("other: 1\n"), ConfigYaml.parse("other: 1\n"),
                        Siren.class, "siren.yml", refusal -> { }))
                .isInstanceOf(SerializationException.class)
                .hasMessageContaining("siren-sound");
        Assertions.assertThat(ConfigMapping.read(ConfigYaml.parse("siren-sound: 'bell'\n"), ConfigYaml.parse("other: 1\n"),
                Siren.class, "siren.yml", refusal -> { }).sirenSound()).isEqualTo("bell");
    }

    @ConfigSerializable
    record Hook(@Setting("url") @Required @NotNull String url, @Setting("events") @Required @NotNull List<String> events) {
    }

    @ConfigSerializable
    record Hooks(@Setting("hooks") @Required @NotNull Map<String, Hook> hooks) {
    }

    @Test
    @DisplayName("an entry the operator added that lacks a key is left out with a warning naming it, and the others load")
    void anOperatorEntryMissingAKeyIsLeftOut() throws Exception {
        List<String> refusals = new ArrayList<>();
        Hooks hooks = ConfigMapping.read(
                ConfigYaml.parse("hooks:\n  broken:\n    events: [a]\n  kept:\n    url: 'u'\n    events: [b]\n"),
                ConfigYaml.parse("hooks: {}\n"), Hooks.class, "hooks.yml", refusals::add);

        Assertions.assertThat(hooks.hooks()).containsOnlyKeys("kept");
        Assertions.assertThat(refusals).singleElement().asString()
                .contains("hooks.yml", "'hooks.broken' is left out", "no value for 'url'", "Write 'url:'");
    }
}
