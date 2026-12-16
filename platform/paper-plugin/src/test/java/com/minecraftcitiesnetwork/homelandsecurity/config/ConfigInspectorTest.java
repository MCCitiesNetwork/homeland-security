package com.minecraftcitiesnetwork.homelandsecurity.config;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledResources;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import org.assertj.core.api.Assertions;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** What {@code /hs admin config} reports for a key the file writes blank, and for one it lacks. */
class ConfigInspectorTest {

    @ConfigSerializable
    record InspectedSettings(
            @Setting("alarm-sound") @Required @NotNull String alarmSound,
            @Setting("alarm-seconds") int alarmSeconds
    ) {}

    @TempDir
    Path jar;

    @TempDir
    Path dataFolder;

    private Map<String, ConfigInspector.FieldReport> inspect(String live) throws IOException {
        Files.createDirectories(jar.resolve("game-config"));
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(jar.resolve("game-config/alarm.yml"), "alarm-sound: 'block.bell.use'\nalarm-seconds: 30\n");
        Files.writeString(dataFolder.resolve("game-config/alarm.yml"), live);
        ConfigInspector inspector = new ConfigInspector(new BundledYaml(dataFolder, BundledResources.directory(jar)));
        ConfigManager.RegisteredConfig config = new ConfigManager.RegisteredConfig(
                "alarm", ConfigFolder.GAME_CONFIGS, "alarm.yml", InspectedSettings.class, value -> value, value -> { });
        ConfigInspector.ConfigInspection inspection = inspector.inspectAsync(config).join();
        return inspection.fields().stream()
                .collect(Collectors.toMap(ConfigInspector.FieldReport::key, field -> field));
    }

    @Test
    @DisplayName("a key written with nothing after it is present and blank, not absent")
    void aBlankKeyIsPresent() throws IOException {
        ConfigInspector.FieldReport sound = inspect("alarm-sound:\nalarm-seconds: 30\n").get("alarm-sound");

        Assertions.assertThat(sound.present()).isTrue();
        Assertions.assertThat(sound.value()).isEqualTo(Optional.of(""));
    }

    @Test
    @DisplayName("a key the file lacks is still absent")
    void anAbsentKeyIsAbsent() throws IOException {
        ConfigInspector.FieldReport sound = inspect("alarm-seconds: 30\n").get("alarm-sound");

        Assertions.assertThat(sound.present()).isFalse();
    }
}
