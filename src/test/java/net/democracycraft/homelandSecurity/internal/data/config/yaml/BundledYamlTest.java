package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import static org.assertj.core.api.Assertions.assertThat;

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

        assertThat(loaded.seeded()).isTrue();
        assertThat(live()).isEqualTo(SHIPPED);
        assertThat(loaded.node().node("alarm-seconds").getInt()).isEqualTo(30);
    }

    @Test
    @DisplayName("the shipped file is always written under defaults/ for an operator to compare against")
    void theReferenceCopyIsWritten() throws IOException {
        files.load(FILE);

        assertThat(dataFolder.resolve(BundledYaml.REFERENCE_DIRECTORY).resolve(FILE)).hasContent(SHIPPED);
    }

    @Test
    @DisplayName("an upgrade adds the new key with its comment and leaves the operator's file otherwise alone")
    void aNewKeyIsAddedWithItsComment() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve(FILE), "# my note\nalarm-seconds: 90\n");

        BundledYaml.Loaded loaded = files.load(FILE);

        assertThat(loaded.added()).containsExactly("alarm-sound");
        assertThat(live()).isEqualTo("# my note\nalarm-seconds: 90\n\n# The sound played when it starts. Leave empty to disable.\nalarm-sound: 'block.bell.use'\n");
        assertThat(loaded.node().node("alarm-seconds").getInt()).as("the operator's value wins").isEqualTo(90);
    }

    @Test
    @DisplayName("a sound the operator switched off stays off")
    void aBlankValueStaysBlank() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve(FILE), "alarm-seconds: 90\nalarm-sound: ''\n");

        BundledYaml.Loaded loaded = files.load(FILE);

        assertThat(loaded.added()).isEmpty();
        assertThat(loaded.node().node("alarm-sound").getString()).isEmpty();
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

        assertThat(Files.getLastModifiedTime(file)).isEqualTo(before);
        assertThat(live()).isEqualTo("alarm-seconds: 90   # tuned for the arena\nalarm-sound: 'x'\n");
    }

    @Test
    @DisplayName("a file that is not valid YAML is left alone, and the shipped settings are used until it is fixed")
    void anUnreadableFileFallsBackToShipped() throws IOException {
        Files.createDirectories(dataFolder.resolve("game-config"));
        Files.writeString(dataFolder.resolve(FILE), "alarm-seconds: [90\n");

        BundledYaml.Loaded loaded = files.load(FILE);

        assertThat(loaded.unreadable()).isNotBlank();
        assertThat(loaded.node().node("alarm-seconds").getInt()).isEqualTo(30);
        assertThat(live()).isEqualTo("alarm-seconds: [90\n");
    }

    @Test
    @DisplayName("a shipped clue arrives once; one the operator deletes stays deleted")
    void aDeletedShippedFileStaysDeleted() throws IOException {
        Files.writeString(jar.resolve("game-config/clues/arrow.yml"), "key: arrow\n");

        assertThat(files.seedDirectory("game-config/clues")).containsExactly("arrow.yml");
        Files.delete(dataFolder.resolve("game-config/clues/arrow.yml"));

        assertThat(files.seedDirectory("game-config/clues")).isEmpty();
        assertThat(dataFolder.resolve("game-config/clues/arrow.yml")).doesNotExist();
    }

    @Test
    @DisplayName("a clue added in a later release still arrives at a folder that has had the others")
    void aNewShippedFileStillArrives() throws IOException {
        Files.writeString(jar.resolve("game-config/clues/arrow.yml"), "key: arrow\n");
        files.seedDirectory("game-config/clues");

        Files.writeString(jar.resolve("game-config/clues/casing.yml"), "key: casing\n");

        assertThat(files.seedDirectory("game-config/clues")).containsExactly("casing.yml");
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

        assertThat(Files.getLastModifiedTime(marker)).isEqualTo(before);
    }

    @Test
    @DisplayName("a folder from before the marker existed counts what it has, and gets only what it lacks")
    void aFolderFromBeforeTheMarkerKeepsWhatItHas() throws IOException {
        Files.writeString(jar.resolve("game-config/clues/arrow.yml"), "key: arrow\n");
        Files.writeString(jar.resolve("game-config/clues/casing.yml"), "key: casing\n");
        Files.createDirectories(dataFolder.resolve("game-config/clues"));
        Files.writeString(dataFolder.resolve("game-config/clues/arrow.yml"), "key: my arrow\n");

        assertThat(files.seedDirectory("game-config/clues")).containsExactly("casing.yml");
        assertThat(dataFolder.resolve("game-config/clues/arrow.yml")).hasContent("key: my arrow\n");
    }
}
