package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledResources;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;

/**
 * A reload reads every file before it stores any. One file an operator broke must not leave the
 * server running half on the new settings and half on the old.
 */
class ConfigManagerTest {

    @ConfigSerializable
    record AlarmSettings(@Setting("alarm-seconds") int alarmSeconds) {
    }

    @ConfigSerializable
    record GateSettings(@Setting("gate-blocks") int gateBlocks) {
    }

    @TempDir
    Path jar;

    @TempDir
    Path dataFolder;

    private final AtomicReference<AlarmSettings> alarm = new AtomicReference<>();
    private final AtomicReference<GateSettings> gate = new AtomicReference<>();
    /** The server's main thread as the manager sees it: runs each task at once unless a test swaps it. */
    private Executor mainThread = Runnable::run;
    private ConfigManager configs;

    @BeforeEach
    void ship() throws IOException {
        Files.createDirectories(jar.resolve("game-config"));
        Files.writeString(jar.resolve("game-config/alarm.yml"), "# Seconds.\nalarm-seconds: 30\n");
        Files.writeString(jar.resolve("game-config/gate.yml"), "# Blocks.\ngate-blocks: 4\n");
        Logger quiet = Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        configs = new ConfigManager(quiet, new BundledYaml(dataFolder, BundledResources.directory(jar)),
                task -> mainThread.execute(task))
                .register(ConfigFolder.GAME_CONFIGS, "alarm.yml", AlarmSettings.class, alarm::set, "Alarm")
                .register(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, gate::set, "Gate");
    }

    @AfterEach
    void restoreTheStatics() {
        StyledLog.configure(Logger.getAnonymousLogger(), "info");
        PlayerNames.configure("", "");
        Messages.apply(CommentedConfigurationNode.root());
    }

    private void operatorWrites(String file, String text) throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve("game-config").resolve(file), text);
    }

    @Test
    @DisplayName("when every file reads, every config is stored")
    void aReloadThatReadsEverythingStoresEverything() throws IOException {
        operatorWrites("alarm.yml", "alarm-seconds: 90\n");
        operatorWrites("gate.yml", "gate-blocks: 7\n");

        configs.reloadAll().join();

        Assertions.assertThat(alarm.get()).isEqualTo(new AlarmSettings(90));
        Assertions.assertThat(gate.get()).isEqualTo(new GateSettings(7));
    }

    @Test
    @DisplayName("every config is stored in one task on the main thread, and the reload ends after it")
    void everyConfigIsStoredInOneMainThreadTask() throws Exception {
        operatorWrites("alarm.yml", "alarm-seconds: 90\n");
        operatorWrites("gate.yml", "gate-blocks: 7\n");
        List<Runnable> queued = new CopyOnWriteArrayList<>();
        CountDownLatch asked = new CountDownLatch(1);
        mainThread = task -> {
            queued.add(task);
            asked.countDown();
        };

        CompletableFuture<Void> reload = configs.reloadAll();
        Assertions.assertThat(asked.await(5, TimeUnit.SECONDS)).as("the main thread was asked").isTrue();

        Assertions.assertThat(alarm.get()).as("nothing is stored before the main thread runs the task").isNull();
        Assertions.assertThat(gate.get()).isNull();
        Assertions.assertThat(reload).isNotDone();

        queued.getFirst().run();
        reload.get(5, TimeUnit.SECONDS);

        Assertions.assertThat(queued).as("one task for every config").hasSize(1);
        Assertions.assertThat(alarm.get()).isEqualTo(new AlarmSettings(90));
        Assertions.assertThat(gate.get()).isEqualTo(new GateSettings(7));
    }

    @Test
    @DisplayName("a reload that fails to read asks nothing of the main thread")
    void aFailedReadQueuesNoMainThreadTask() throws IOException {
        operatorWrites("gate.yml", "gate-blocks: [unclosed\n");
        List<Runnable> queued = new CopyOnWriteArrayList<>();
        mainThread = queued::add;

        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class);
        Assertions.assertThat(queued).isEmpty();
    }

    @Test
    @DisplayName("a main thread that refuses the task fails the reload instead of leaving it waiting")
    void aRefusedMainThreadFailsTheReload() {
        mainThread = task -> {
            throw new IllegalStateException("the plugin is disabled");
        };

        Assertions.assertThatThrownBy(() -> configs.reloadAll().get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasRootCauseMessage("the plugin is disabled");
        Assertions.assertThat(alarm.get()).isNull();
    }

    @Test
    @DisplayName("a store that throws fails the reload instead of leaving it waiting")
    void aStoreThatThrowsFailsTheReload() {
        configs.register(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, settings -> {
            throw new IllegalStateException("cannot store the gate");
        }, "GateTwice");

        Assertions.assertThatThrownBy(() -> configs.reloadAll().get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasRootCauseMessage("cannot store the gate");
    }

    @Test
    @DisplayName("one file that is not YAML fails the reload, and the settings already in force stay")
    void oneBrokenFileKeepsEveryPreviousSetting() throws IOException {
        operatorWrites("alarm.yml", "alarm-seconds: 90\n");
        operatorWrites("gate.yml", "gate-blocks: 7\n");
        configs.reloadAll().join();

        operatorWrites("alarm.yml", "alarm-seconds: 120\n");
        operatorWrites("gate.yml", "gate-blocks: [unclosed\n");

        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class)
                .hasMessageContaining("game-config/gate.yml");
        Assertions.assertThat(alarm.get()).as("the file that did read is not stored either").isEqualTo(new AlarmSettings(90));
        Assertions.assertThat(gate.get()).isEqualTo(new GateSettings(7));
    }

    @Test
    @DisplayName("a transform that throws fails the reload before anything is stored")
    void aTransformThatThrowsStoresNothing() throws IOException {
        AtomicReference<String> label = new AtomicReference<>();
        configs.registerTransform(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class,
                settings -> {
                    throw new IllegalStateException("cannot build the gate");
                }, label::set, "GateLabel");

        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class);
        Assertions.assertThat(alarm.get()).isNull();
        Assertions.assertThat(label.get()).isNull();
    }

    @Test
    @DisplayName("settings that are not one file are stored with the files, in the same task")
    void preparedSettingsAreStoredWithTheFiles() throws Exception {
        AtomicReference<String> clues = new AtomicReference<>();
        configs.registerPrepared("Clues", "driven-clues", () -> "two clues", clues::set);
        List<Runnable> queued = new CopyOnWriteArrayList<>();
        CountDownLatch asked = new CountDownLatch(1);
        mainThread = task -> {
            queued.add(task);
            asked.countDown();
        };

        CompletableFuture<Void> reload = configs.reloadAll();
        Assertions.assertThat(asked.await(5, TimeUnit.SECONDS)).as("the main thread was asked").isTrue();
        Assertions.assertThat(clues.get()).as("nothing is stored before the main thread runs the task").isNull();

        queued.getFirst().run();
        reload.get(5, TimeUnit.SECONDS);

        Assertions.assertThat(queued).as("one task for the files and the prepared settings").hasSize(1);
        Assertions.assertThat(clues.get()).isEqualTo("two clues");
        Assertions.assertThat(alarm.get()).isEqualTo(new AlarmSettings(30));
        Assertions.assertThat(configs.configNames()).as("not listed").doesNotContain("Clues");
    }

    @Test
    @DisplayName("prepared settings that cannot be read fail the reload by what they are read from, and no file is stored")
    void preparedSettingsThatThrowStoreNothing() {
        AtomicReference<String> clues = new AtomicReference<>();
        configs.registerPrepared("Clues", "driven-clues", () -> {
            throw new IllegalStateException("the folder cannot be listed");
        }, clues::set);

        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class)
                .hasMessageContaining("driven-clues: the folder cannot be listed");
        Assertions.assertThat(alarm.get()).isNull();
        Assertions.assertThat(clues.get()).isNull();
    }

    @Test
    @DisplayName("config.yml is loaded with the others: a reload another file fails applies none of it, statics included")
    void aFailedReloadAppliesNothingFromConfigYml() throws IOException {
        // A real server always has the whole shipped config.yml to fill from.
        Files.copy(Modules.plugin().resolve("src/main/resources/config.yml"), jar.resolve("config.yml"));
        AtomicReference<PluginSettings> settings = new AtomicReference<>();
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        configs.registerHidden(ConfigFolder.ROOT, "config.yml", PluginSettings.class, read -> read, read -> {
            settings.set(read);
            StyledLog.configure(log, read.logging().level());
            PlayerNames.configure(read.display().unknownPlayerName(), read.display().noPlayersText());
        }, "Plugin");
        Files.writeString(dataFolder.resolve("config.yml"), "display:\n  unknown-player-name: Nobody\n  no-players-text: none\n"
                + "logging:\n  level: info\n");
        operatorWrites("alarm.yml", "alarm-seconds: 90\n");
        operatorWrites("gate.yml", "gate-blocks: 7\n");
        configs.reloadAll().join();
        Assertions.assertThat(PlayerNames.unknownName()).isEqualTo("Nobody");
        Assertions.assertThat(StyledLog.level()).isEqualTo(StyledLog.Verbosity.INFO);

        Files.writeString(dataFolder.resolve("config.yml"), "display:\n  unknown-player-name: Stranger\n  no-players-text: nobody\n"
                + "logging:\n  level: all\n");
        operatorWrites("gate.yml", "gate-blocks: [unclosed\n");

        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class);
        Assertions.assertThat(settings.get().display().unknownPlayerName()).isEqualTo("Nobody");
        Assertions.assertThat(PlayerNames.unknownName()).as("the display names are what they were").isEqualTo("Nobody");
        Assertions.assertThat(StyledLog.level()).as("the logging verbosity is what it was").isEqualTo(StyledLog.Verbosity.INFO);

        operatorWrites("gate.yml", "gate-blocks: 8\n");
        configs.reloadAll().join();
        Assertions.assertThat(PlayerNames.unknownName()).isEqualTo("Stranger");
        Assertions.assertThat(StyledLog.level()).isEqualTo(StyledLog.Verbosity.ALL);
    }

    @Test
    @DisplayName("a hidden config is not offered to the admin inspector")
    void aHiddenConfigIsNotListed() {
        configs.registerHidden(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, read -> read, read -> { }, "Secret");

        Assertions.assertThat(configs.configNames()).doesNotContain("Secret");
        Assertions.assertThat(configs.getConfig("Secret")).isEmpty();
    }

    @Test
    @DisplayName("a file that is not UTF-8 fails the reload by name, saying what to do")
    void aFileThatIsNotUtf8FailsByName() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.write(dataFolder.resolve("game-config/gate.yml"), "gate-blocks: 7\n# \u00e9\n".getBytes(StandardCharsets.UTF_16));

        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class)
                .hasMessageContaining("game-config/gate.yml")
                .hasMessageContaining("Save it as UTF-8");
    }

    @Test
    @DisplayName("an early peek at a file says nothing, so the full load reports a missing key once")
    void aPeekIsSilent() throws IOException {
        List<String> said = new ArrayList<>();
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                said.add(logRecord.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        BundledYaml files = new BundledYaml(dataFolder, BundledResources.directory(jar));
        operatorWrites("alarm.yml", "# nothing\n");

        ConfigManager.peekNow(files, "game-config/alarm.yml", AlarmSettings.class);
        Assertions.assertThat(said).isEmpty();

        ConfigManager.readNow(files, log, "game-config/alarm.yml", AlarmSettings.class);
        Assertions.assertThat(said).hasSize(1).first().asString().contains("alarm-seconds");
    }

    private void registerMessages() {
        configs.registerHiddenFile(ConfigFolder.ROOT, "messages.yml", Messages::apply, "Messages");
    }

    private void messagesShipAndOperatorWrites(String shipped, String operator) throws IOException {
        Files.writeString(jar.resolve("messages.yml"), shipped);
        Files.writeString(dataFolder.resolve("messages.yml"), operator);
    }

    @Test
    @DisplayName("an invalid messages.yml fails the reload by name, stores no config and keeps the old lines")
    void anInvalidMessagesFileStoresNothing() throws IOException {
        registerMessages();
        messagesShipAndOperatorWrites("greeting: Hello\n", "greeting: Howdy\n");
        operatorWrites("alarm.yml", "alarm-seconds: 90\n");
        operatorWrites("gate.yml", "gate-blocks: 7\n");
        configs.reloadAll().join();
        Assertions.assertThat(Messages.template("greeting")).isEqualTo("Howdy");

        Files.writeString(dataFolder.resolve("messages.yml"), "greeting: [unclosed\n");
        operatorWrites("alarm.yml", "alarm-seconds: 120\n");

        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class)
                .hasMessageContaining("messages.yml");
        Assertions.assertThat(alarm.get()).isEqualTo(new AlarmSettings(90));
        Assertions.assertThat(Messages.template("greeting")).isEqualTo("Howdy");
    }

    @Test
    @DisplayName("an invalid config file leaves the old lines in force, and a valid reload swaps both")
    void messagesFollowTheRestOfTheLoad() throws IOException {
        registerMessages();
        messagesShipAndOperatorWrites("greeting: Hello\n", "greeting: Howdy\n");
        operatorWrites("alarm.yml", "alarm-seconds: 90\n");
        operatorWrites("gate.yml", "gate-blocks: 7\n");
        configs.reloadAll().join();

        Files.writeString(dataFolder.resolve("messages.yml"), "greeting: Hi\n");
        operatorWrites("gate.yml", "gate-blocks: [unclosed\n");
        Assertions.assertThatThrownBy(() -> configs.reloadAll().join())
                .hasCauseInstanceOf(ConfigManager.ConfigLoadException.class);
        Assertions.assertThat(Messages.template("greeting")).isEqualTo("Howdy");

        operatorWrites("gate.yml", "gate-blocks: 8\n");
        configs.reloadAll().join();
        Assertions.assertThat(Messages.template("greeting")).isEqualTo("Hi");
        Assertions.assertThat(gate.get()).isEqualTo(new GateSettings(8));
    }

    @Test
    @DisplayName("a name already registered, hidden or not, is refused by every registration")
    void aDuplicateNameIsRefusedEverywhere() {
        configs.registerHidden(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, read -> read, read -> { }, "Secret");

        Assertions.assertThatThrownBy(() -> configs.register(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, read -> { }, "secret"))
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> configs.registerTransform(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class,
                read -> read, read -> { }, "SECRET")).isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> configs.registerHidden(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class,
                read -> read, read -> { }, "Alarm")).isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> configs.registerHiddenFile(ConfigFolder.ROOT, "messages.yml", node -> { }, "Gate"))
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> configs.registerPrepared("alarm", "a folder", () -> "", read -> { }))
                .isInstanceOf(IllegalArgumentException.class);
        configs.registerPrepared("Folder", "a folder", () -> "", read -> { });
        Assertions.assertThatThrownBy(() -> configs.register(ConfigFolder.GAME_CONFIGS, "gate.yml", GateSettings.class, read -> { }, "folder"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("an early read: unreadable answers the shipped values and says why, silently; missing is seeded; valid reads")
    void anEarlyReadDecidesTheBoot() throws IOException {
        BundledYaml files = new BundledYaml(dataFolder, BundledResources.directory(jar));

        ConfigManager.Peeked<GateSettings> fresh = ConfigManager.peekNow(files, "game-config/gate.yml", GateSettings.class);
        Assertions.assertThat(fresh.unreadable()).isEmpty();
        Assertions.assertThat(fresh.value()).isEqualTo(new GateSettings(4));
        Assertions.assertThat(dataFolder.resolve("game-config/gate.yml")).as("seeded from the jar").exists();

        operatorWrites("gate.yml", "gate-blocks: 9\n");
        Assertions.assertThat(ConfigManager.peekNow(files, "game-config/gate.yml", GateSettings.class).value())
                .isEqualTo(new GateSettings(9));

        operatorWrites("gate.yml", "gate-blocks: [unclosed\n");
        ConfigManager.Peeked<GateSettings> broken = ConfigManager.peekNow(files, "game-config/gate.yml", GateSettings.class);
        Assertions.assertThat(broken.value()).as("the shipped values").isEqualTo(new GateSettings(4));
        String line = ConfigManager.unreadableLine("game-config/gate.yml", broken.unreadable().orElseThrow());
        Assertions.assertThat(line).startsWith("game-config/gate.yml could not be read. The file is not valid YAML")
                .endsWith("The shipped file is at defaults/game-config/gate.yml.");

        Files.write(dataFolder.resolve("game-config/gate.yml"), "gate-blocks: 7\n# \u00e9\n".getBytes(StandardCharsets.ISO_8859_1));
        Assertions.assertThat(ConfigManager.peekNow(files, "game-config/gate.yml", GateSettings.class).unreadable())
                .hasValueSatisfying(reason -> Assertions.assertThat(reason).contains("Save it as UTF-8"));
    }
}
