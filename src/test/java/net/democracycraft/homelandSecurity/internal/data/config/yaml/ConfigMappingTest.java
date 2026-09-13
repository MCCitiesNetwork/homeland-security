package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.spongepowered.configurate.serialize.SerializationException;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

        assertThat(alarm).isEqualTo(new Alarm(30, "my.sound"));
        assertThat(refusals).singleElement().asString()
                .contains("game-config/alarm.yml", "alarm-seconds", "thirty", "30");
    }

    @Test
    void aGoodFileReadsWithoutRefusals() throws Exception {
        List<String> refusals = new ArrayList<>();
        Alarm alarm = ConfigMapping.read(ConfigYaml.parse(SHIPPED), ConfigYaml.parse(SHIPPED), Alarm.class, "a.yml", refusals::add);

        assertThat(alarm).isEqualTo(new Alarm(30, "block.bell.use"));
        assertThat(refusals).isEmpty();
    }

    @Test
    @DisplayName("when the shipped file cannot supply the key either, the read fails: the jar is wrong, not the operator")
    void aKeyTheShippedFileCannotSupplyFails() {
        assertThatThrownBy(() -> ConfigMapping.read(
                ConfigYaml.parse("alarm-seconds: thirty\n"),
                ConfigYaml.parse("alarm-seconds: also-wrong\n"), Alarm.class, "a.yml", _ -> { }))
                .isInstanceOf(SerializationException.class);
    }
}
