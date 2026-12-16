package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledResources;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/** What a sender is told when a reload fails. */
class ReloadFailureTest {

    @ConfigSerializable
    record GateSettings(@Setting("gate-blocks") int gateBlocks) {
    }

    @TempDir
    Path jar;

    @TempDir
    Path dataFolder;

    @Test
    @DisplayName("a config file that cannot be read is answered with the settings staying, and each file with its reason")
    void aConfigFailureSaysTheOldSettingsStay() throws IOException {
        Files.createDirectories(jar.resolve("game-config"));
        Files.writeString(jar.resolve("game-config/gate.yml"), "# Blocks.\ngate-blocks: 4\n");
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve("game-config/gate.yml"), "gate-blocks: [unclosed\n");
        Logger quiet = Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        ConfigManager configs = new ConfigManager(quiet, new BundledYaml(dataFolder, BundledResources.directory(jar)), Runnable::run)
                .register(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, settings -> { }, "Gate");

        Throwable failure = Assertions.catchThrowable(() -> configs.reloadAll().join());

        Assertions.assertThat(failure).isInstanceOf(CompletionException.class);
        List<ReloadFailure.Reply> replies = ReloadFailure.replies(failure);
        Assertions.assertThat(replies).hasSize(2);
        Assertions.assertThat(replies.get(0).key()).isEqualTo(MessageKeys.RELOAD_FAILED_KEPT);
        Assertions.assertThat(replies.get(1).key()).isEqualTo(MessageKeys.RELOAD_FAILED_FILE);
        Assertions.assertThat(replies.get(1).values().get("error"))
                .startsWith("game-config/gate.yml: ")
                .contains("not valid YAML");
    }

    @Test
    @DisplayName("one line for a screen: the first failed file, and how many more the console has")
    void aScreenGetsOneLine() throws IOException {
        Files.createDirectories(jar.resolve("game-config"));
        Files.writeString(jar.resolve("game-config/gate.yml"), "# Blocks.\ngate-blocks: 4\n");
        Files.writeString(jar.resolve("game-config/door.yml"), "# Blocks.\ngate-blocks: 4\n");
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve("game-config/gate.yml"), "gate-blocks: [unclosed\n");
        Logger quiet = Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        ConfigManager one = new ConfigManager(quiet, new BundledYaml(dataFolder, BundledResources.directory(jar)), Runnable::run)
                .register(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, settings -> { }, "Gate");
        Throwable single = Assertions.catchThrowable(() -> one.reloadAll().join());
        Files.writeString(dataFolder.resolve("game-config/door.yml"), "gate-blocks: [unclosed\n");
        ConfigManager two = new ConfigManager(quiet, new BundledYaml(dataFolder, BundledResources.directory(jar)), Runnable::run)
                .register(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, settings -> { }, "Gate")
                .register(ConfigFolder.GAME_CONFIGS, "door.yml", GateSettings.class, settings -> { }, "Door");
        Throwable several = Assertions.catchThrowable(() -> two.reloadAll().join());

        ReloadFailure.Reply alone = ReloadFailure.statusLine(single).orElseThrow();
        Assertions.assertThat(alone.key()).isEqualTo(MessageKeys.RELOAD_FAILED_STATUS);
        Assertions.assertThat(alone.values().get("error")).startsWith("game-config/gate.yml: ");
        ReloadFailure.Reply many = ReloadFailure.statusLine(several).orElseThrow();
        Assertions.assertThat(many.key()).isEqualTo(MessageKeys.RELOAD_FAILED_STATUS_MORE);
        Assertions.assertThat(many.values()).containsEntry("count", "1");
        Assertions.assertThat(ReloadFailure.statusLine(new IllegalStateException("tools"))).isEmpty();
    }

    @Test
    @DisplayName("any other failure keeps the generic line, since the configs were stored by then")
    void anotherFailureKeepsTheGenericLine() {
        Assertions.assertThat(ReloadFailure.replies(new IllegalStateException("tools")))
                .containsExactly(new ReloadFailure.Reply(MessageKeys.RELOAD_FAILED, Map.of()));
    }
}
