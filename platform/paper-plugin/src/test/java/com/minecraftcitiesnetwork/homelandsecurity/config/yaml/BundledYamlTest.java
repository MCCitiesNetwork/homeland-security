package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.Assertions;


/**
 * Seeding, merging and reference copies against a real data folder, with the shipped files coming
 * from a directory laid out like the jar.
 */
class BundledYamlTest {

    private static final String FILE = "game-config/alarm.yml";
    private static final String SHIPPED = """
            # How long the alarm lasts, in seconds.
            alarm-seconds: 30
            # The sound played when it starts. Leave empty to disable.
            alarm-sound: 'block.bell.use'
            """;

    @TempDir
    Path jar;

    @TempDir
    Path dataFolder;

    private BundledYaml files;

    @BeforeEach
    void ship() throws IOException {
        Files.createDirectories(jar.resolve("game-config/clues"));
        Files.writeString(jar.resolve(FILE), SHIPPED);
        files = new BundledYaml(dataFolder, BundledResources.directory(jar));
    }

    private String live() throws IOException {
        return Files.readString(dataFolder.resolve(FILE), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("a server without the file gets the shipped one byte for byte, comments included")
    void aMissingFileIsSeeded() throws IOException {
        BundledYaml.Loaded loaded = files.load(FILE);

        Assertions.assertThat(loaded.seeded()).isTrue();
        Assertions.assertThat(live()).isEqualTo(SHIPPED);
        Assertions.assertThat(loaded.node().node("alarm-seconds").getInt()).isEqualTo(30);
    }

    @Test
    @DisplayName("the shipped file is always written under defaults/ for an operator to compare against")
    void theReferenceCopyIsWritten() throws IOException {
        files.load(FILE);

        Assertions.assertThat(dataFolder.resolve(BundledYaml.REFERENCE_DIRECTORY).resolve(FILE)).hasContent(SHIPPED);
    }

    @Test
    @DisplayName("an upgrade's new key is used with its shipped value, and the operator's file is not touched")
    void aNewKeyIsFilledInMemoryAndTheFileIsLeftAlone() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Path file = dataFolder.resolve(FILE);
        Files.writeString(file, "# my note\nalarm-seconds: 90\n");
        FileTime before = FileTime.fromMillis(1_000_000_000L);
        Files.setLastModifiedTime(file, before);

        BundledYaml.Loaded loaded = files.load(FILE);

        Assertions.assertThat(loaded.missing()).containsExactly("alarm-sound");
        Assertions.assertThat(live()).as("not a byte of the operator's file changes").isEqualTo("# my note\nalarm-seconds: 90\n");
        Assertions.assertThat(Files.getLastModifiedTime(file)).isEqualTo(before);
        Assertions.assertThat(loaded.node().node("alarm-sound").getString()).isEqualTo("block.bell.use");
        Assertions.assertThat(loaded.node().node("alarm-seconds").getInt()).as("the operator's value wins").isEqualTo(90);
    }

    @Test
    @DisplayName("a sound the operator switched off stays off")
    void aBlankValueStaysBlank() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve(FILE), "alarm-seconds: 90\nalarm-sound: ''\n");

        BundledYaml.Loaded loaded = files.load(FILE);

        Assertions.assertThat(loaded.missing()).isEmpty();
        Assertions.assertThat(loaded.node().node("alarm-sound").getString()).isEmpty();
    }

    @Test
    @DisplayName("a key written with nothing after it is the operator's blank, not a missing key")
    void aBareKeyReadsAsBlank() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve(FILE), "alarm-seconds: 90\nalarm-sound:\n");

        BundledYaml.Loaded loaded = files.load(FILE);

        Assertions.assertThat(loaded.missing()).isEmpty();
        Assertions.assertThat(loaded.node().node("alarm-sound").virtual()).as("the key is there").isFalse();
        Assertions.assertThat(loaded.node().node("alarm-sound").getString()).as("and switched off, not the shipped bell").isEmpty();
    }

    @Test
    @DisplayName("a list written with nothing under it is an empty list")
    void aBareListReadsAsEmpty() throws IOException {
        Files.writeString(jar.resolve("game-config/groups.yml"), "# Groups.\ngroups:\n  - jailed\n");
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve("game-config/groups.yml"), "groups:\n");

        BundledYaml.Loaded loaded = files.load("game-config/groups.yml", Groups.class);

        Assertions.assertThat(loaded.missing()).isEmpty();
        Assertions.assertThat(loaded.node().node("groups").isList()).isTrue();
        Assertions.assertThat(loaded.node().node("groups").childrenList()).isEmpty();
    }

    @ConfigSerializable
    record Groups(@Setting("groups") @Required @NotNull List<String> groups) {
    }

    @ConfigSerializable
    record Audit(@Setting("report-file") @Required @NotNull String reportFile) {
    }

    @ConfigSerializable
    record Settings(@Setting("level") @Required @NotNull String level, @Setting("audit") @Required @NotNull Audit audit) {
    }

    @Test
    @DisplayName("a section written with nothing under it has the shipped keys, and the load names them once")
    void aBareSectionIsFilledFromTheShippedOne() throws IOException {
        Files.writeString(jar.resolve("config.yml"), "# Level.\nlevel: info\n# Audit.\naudit:\n  # File.\n  report-file: 'audit.tsv'\n");
        Files.writeString(dataFolder.resolve("config.yml"), "level: warn\naudit:\n");

        BundledYaml.Loaded loaded = files.load("config.yml", Settings.class);
        List<String> refusals = new ArrayList<>();
        Settings settings = ConfigMapping.read(loaded.node(), loaded.shipped(), Settings.class, "config.yml", refusals::add);

        Assertions.assertThat(loaded.missing()).containsExactly("audit.report-file");
        Assertions.assertThat(settings).isEqualTo(new Settings("warn", new Audit("audit.tsv")));
        Assertions.assertThat(refusals).as("nothing is refused: the section is not read as an empty one").isEmpty();
    }

    @ConfigSerializable
    record Hook(@Setting("url") @Required @NotNull String url, @Setting("events") @Required @NotNull List<String> events) {
    }

    @ConfigSerializable
    record Hooks(@Setting("hooks") @Required @NotNull Map<String, Hook> hooks) {
    }

    @Test
    @DisplayName("a key written with nothing after it in an entry nothing ships reads as blank, by the type it is read as")
    void aBareKeyInAnOperatorEntryIsBlankedByItsType() throws IOException {
        Files.writeString(jar.resolve("game-config/hooks.yml"), "# Hooks.\nhooks: {}\n");
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve("game-config/hooks.yml"), "hooks:\n  off:\n    url:\n    events:\n");

        BundledYaml.Loaded loaded = files.load("game-config/hooks.yml", Hooks.class);
        Hooks hooks = ConfigMapping.read(loaded.node(), loaded.shipped(), Hooks.class, "hooks.yml", refusal -> { });

        Assertions.assertThat(hooks.hooks().get("off")).isEqualTo(new Hook("", List.of()));
    }

    @Test
    @DisplayName("a file the jar does not ship is read with its bare keys blanked and nothing filled")
    void anOperatorOwnFileIsBlankedAndNotFilled() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config/clues"));
        Files.writeString(dataFolder.resolve("game-config/clues/own.yml"), "groups:\n");

        BundledYaml.Loaded loaded = files.loadOwn("game-config/clues/own.yml", Groups.class);

        Assertions.assertThat(loaded.unreadable()).isEmpty();
        Assertions.assertThat(loaded.missing()).isEmpty();
        Assertions.assertThat(loaded.node().node("groups").childrenList()).isEmpty();
        Assertions.assertThat(loaded.node().node("groups").isList()).isTrue();
    }

    @Test
    @DisplayName("a file that is missing nothing is never written")
    void aCompleteFileIsNotRewritten() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Path file = dataFolder.resolve(FILE);
        Files.writeString(file, "alarm-seconds: 90   # tuned for the arena\nalarm-sound: 'x'\n");
        FileTime before = FileTime.fromMillis(1_000_000_000L);
        Files.setLastModifiedTime(file, before);

        files.load(FILE);

        Assertions.assertThat(Files.getLastModifiedTime(file)).isEqualTo(before);
        Assertions.assertThat(live()).isEqualTo("alarm-seconds: 90   # tuned for the arena\nalarm-sound: 'x'\n");
    }

    @Test
    @DisplayName("a file that is not valid YAML is left alone, and the shipped settings are used until it is fixed")
    void anUnreadableFileFallsBackToShipped() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve(FILE), "alarm-seconds: [90\n");

        BundledYaml.Loaded loaded = files.load(FILE);

        Assertions.assertThat(loaded.unreadable()).hasValueSatisfying(message -> Assertions.assertThat(message).isNotBlank());
        Assertions.assertThat(loaded.node().node("alarm-seconds").getInt()).isEqualTo(30);
        Assertions.assertThat(live()).isEqualTo("alarm-seconds: [90\n");
    }

    @Test
    @DisplayName("a shipped clue arrives once; one the operator deletes stays deleted")
    void aDeletedShippedFileStaysDeleted() throws IOException {
        Files.writeString(jar.resolve("game-config/clues/arrow.yml"), "key: arrow\n");

        Assertions.assertThat(files.seedDirectory("game-config/clues")).containsExactly("arrow.yml");
        Files.delete(dataFolder.resolve("game-config/clues/arrow.yml"));

        Assertions.assertThat(files.seedDirectory("game-config/clues")).isEmpty();
        Assertions.assertThat(dataFolder.resolve("game-config/clues/arrow.yml")).doesNotExist();
    }

    @Test
    @DisplayName("a clue added in a later release still arrives at a folder that has had the others")
    void aNewShippedFileStillArrives() throws IOException {
        Files.writeString(jar.resolve("game-config/clues/arrow.yml"), "key: arrow\n");
        files.seedDirectory("game-config/clues");

        Files.writeString(jar.resolve("game-config/clues/casing.yml"), "key: casing\n");

        Assertions.assertThat(files.seedDirectory("game-config/clues")).containsExactly("casing.yml");
    }

    @Test
    @DisplayName("a folder that has had every shipped file is not written to on the next load")
    void anUnchangedMarkerIsNotRewritten() throws IOException {
        Files.writeString(jar.resolve("game-config/clues/arrow.yml"), "key: arrow\n");
        files.seedDirectory("game-config/clues");
        Path marker = dataFolder.resolve("game-config/clues").resolve(BundledYaml.SHIPPED_MARKER);
        FileTime before = FileTime.fromMillis(1_000_000_000L);
        Files.setLastModifiedTime(marker, before);

        files.seedDirectory("game-config/clues");

        Assertions.assertThat(Files.getLastModifiedTime(marker)).isEqualTo(before);
    }

    @Test
    @DisplayName("a folder from before the marker existed counts what it has, and gets only what it lacks")
    void aFolderFromBeforeTheMarkerKeepsWhatItHas() throws IOException {
        Files.writeString(jar.resolve("game-config/clues/arrow.yml"), "key: arrow\n");
        Files.writeString(jar.resolve("game-config/clues/casing.yml"), "key: casing\n");
        Files.createDirectories(dataFolder.resolve("game-config/clues"));
        Files.writeString(dataFolder.resolve("game-config/clues/arrow.yml"), "key: my arrow\n");

        Assertions.assertThat(files.seedDirectory("game-config/clues")).containsExactly("casing.yml");
        Assertions.assertThat(dataFolder.resolve("game-config/clues/arrow.yml")).hasContent("key: my arrow\n");
    }

    @Test
    @DisplayName("a file whose bytes are not UTF-8 is left alone and reads as unreadable, with what to do")
    void aFileThatIsNotUtf8IsUnreadable() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        byte[] latin1 = "alarm-seconds: 5\n# caf\u00e9\n".getBytes(StandardCharsets.ISO_8859_1);
        Files.write(dataFolder.resolve(FILE), latin1);

        BundledYaml.Loaded loaded = files.load(FILE);

        Assertions.assertThat(loaded.unreadable()).hasValueSatisfying(message -> Assertions.assertThat(message).contains("UTF-8"));
        Assertions.assertThat(loaded.node().node("alarm-seconds").getInt()).as("the shipped value is what reads").isEqualTo(30);
        Assertions.assertThat(Files.readAllBytes(dataFolder.resolve(FILE))).as("the operator's file is untouched").isEqualTo(latin1);
    }
}
