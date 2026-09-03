package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import net.democracycraft.democracyLib.api.config.ConfigValue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.yaml.snakeyaml.Yaml;

/**
 * Checks the shipped YAML against the fields that read it.
 * <p>
 * Nothing else does. {@code game-config/} is not in {@code src/main/resources}, so it is not even in
 * the jar, and the generated loaders read every key defensively:
 * <pre>
 *   if (yamlConfiguration.contains("status-open")) {
 *       this.statusOpen = yamlConfiguration.getString("status-open");
 *   }
 * </pre>
 * A missing or misspelt key therefore leaves the field null and says nothing at all. It surfaces
 * later as a blank line in a menu, or as an {@code IllegalStateException} thrown by some unrelated
 * getter at whatever moment the plugin first needs it.
 */
class ConfigDriftTest {

    /**
     * The only place a config class is tied to its file is {@code registerConfigs()}, and every
     * entry there captures {@code this} in a lambda, so a test cannot call it. Read as text instead.
     */
    private static final Pattern REGISTRATION = Pattern.compile(
            "ConfigFolder\\.([A-Z_]+)\\s*,\\s*\"([^\"]+\\.yml)\"\\s*,\\s*(Generated\\w+)\\.class");

    private static final Path PLUGIN_SOURCE = Path.of(
            "src/main/java/net/democracycraft/homelandSecurity/HomelandSecurity.java");

    private static final Map<String, String> FOLDERS = Map.of(
            "GAME_CONFIGS", "game-config",
            "DRIVEN_CLUES", "game-config/driven-clues",
            "CLUE_COLLECTOR", "game-config/clue-collector",
            "MENU_CONFIGS", "game-config/menu-config",
            "INVESTIGATION_MENUS", "game-config/menu-config/investigation",
            "RECORD_MENUS", "game-config/menu-config/record",
            "JAIL_MENUS", "game-config/menu-config/jail",
            "TOOL_CONFIGS", "game-config/tool-configs",
            "NOTIFICATION_CONFIGS", "game-config/notification-config");

    /**
     * Scanned rather than registered: {@code DrivenItemClueManager.loadClues()} reads whatever is in
     * the folder, so these two legitimately appear in no registration.
     */
    private static final Set<String> SCANNED_FOLDERS = Set.of("game-config/driven-clues");

    private record Registration(String folder, String fileName, String generatedClass) {
        Path path() {
            return repoRoot().resolve(FOLDERS.get(folder)).resolve(fileName);
        }

        @Override
        public String toString() {
            return FOLDERS.get(folder) + "/" + fileName;
        }
    }

    // ---------------------------------------------------------------- the registration table

    private static List<Registration> registrations() throws IOException {
        Matcher matcher = REGISTRATION.matcher(Files.readString(repoRoot().resolve(PLUGIN_SOURCE)));
        Set<Registration> found = new LinkedHashSet<>();
        while (matcher.find()) {
            found.add(new Registration(matcher.group(1), matcher.group(2), matcher.group(3)));
        }
        return List.copyOf(found);
    }

    @Test
    @DisplayName("the registration table is still readable")
    void theRegistrationTableIsStillReadable() throws IOException {
        // Without this, a refactor of registerConfigs() makes every test below pass by matching
        // nothing - the worst outcome available.
        assertThat(registrations())
                .as("ConfigDriftTest reads the config-to-file mapping out of registerConfigs() by "
                        + "pattern. It found too few entries, so the shape has changed and these "
                        + "tests are no longer checking the configs.")
                .hasSizeGreaterThan(60);
    }

    // ---------------------------------------------------------------- keys declared in Java

    private static Map<String, Class<?>> configurableClassesBySimpleName() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("net.democracycraft.homelandSecurity")
                .enableAnnotationInfo()
                .enableMethodInfo()
                .enableFieldInfo()
                .scan()) {
            Map<String, Class<?>> index = new LinkedHashMap<>();
            for (Class<?> type : scan.getClassesWithAnnotation("net.democracycraft.democracyLib.api.config.Configurable")
                    .loadClasses()) {
                index.put(type.getSimpleName(), type);
            }
            return index;
        }
    }

    /** Mirrors ConfigInspector: declared fields up the hierarchy, plus methods on interfaces. */
    private static Set<String> declaredKeys(Class<?> type) {
        Set<String> keys = new TreeSet<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            Stream.of(current.getDeclaredFields())
                    .map(field -> field.getAnnotation(ConfigValue.class))
                    .filter(java.util.Objects::nonNull)
                    .forEach(value -> keys.add(value.fieldName()));
            for (Class<?> face : current.getInterfaces()) {
                Stream.of(face.getMethods())
                        .map(method -> method.getAnnotation(ConfigValue.class))
                        .filter(java.util.Objects::nonNull)
                        .forEach(value -> keys.add(value.fieldName()));
            }
        }
        return keys;
    }

    // ---------------------------------------------------------------- keys present in YAML

    private static Set<String> topLevelKeys(Path yaml) throws IOException {
        try (var reader = Files.newBufferedReader(yaml)) {
            Object loaded = new Yaml().load(reader);
            if (loaded == null) {
                return Set.of();
            }
            if (!(loaded instanceof Map<?, ?> map)) {
                throw new AssertionError(yaml + " does not parse as a mapping");
            }
            Set<String> keys = new TreeSet<>();
            map.keySet().forEach(key -> keys.add(String.valueOf(key)));
            return keys;
        }
    }

    // ---------------------------------------------------------------- the assertions

    @TestFactory
    @DisplayName("every registered config file exists and parses")
    Collection<DynamicTest> everyRegisteredFileExistsAndParses() throws IOException {
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                assertThat(registration.path()).as("registered but not shipped").exists();
                topLevelKeys(registration.path());
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key a config class reads is present in its file")
    Collection<DynamicTest> everyDeclaredKeyIsPresent() throws IOException {
        Map<String, Class<?>> byName = configurableClassesBySimpleName();
        List<DynamicTest> tests = new ArrayList<>();

        for (Registration registration : registrations()) {
            String handWritten = registration.generatedClass().substring("Generated".length());
            Class<?> type = byName.get(handWritten);
            if (type == null) {
                continue;
            }
            tests.add(DynamicTest.dynamicTest(registration + " -> " + handWritten, () -> {
                Set<String> declared = declaredKeys(type);
                Set<String> present = topLevelKeys(registration.path());
                Set<String> missing = new TreeSet<>(declared);
                missing.removeAll(present);

                assertThat(missing)
                        .as("""
                                %s reads these keys and %s does not define them.

                                The generated loader only assigns a field when the key is present, \
                                so each of these leaves its field null with no error - showing up \
                                later as a blank line in a menu, or as an IllegalStateException \
                                from an unrelated getter.""", handWritten, registration)
                        .isEmpty();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key in a config file is read by something")
    Collection<DynamicTest> everyShippedKeyIsRead() throws IOException {
        Map<String, Class<?>> byName = configurableClassesBySimpleName();
        List<DynamicTest> tests = new ArrayList<>();

        for (Registration registration : registrations()) {
            String handWritten = registration.generatedClass().substring("Generated".length());
            Class<?> type = byName.get(handWritten);
            if (type == null) {
                continue;
            }
            tests.add(DynamicTest.dynamicTest(registration + " -> " + handWritten, () -> {
                Set<String> declared = declaredKeys(type);
                Set<String> unknown = new TreeSet<>(topLevelKeys(registration.path()));
                unknown.removeAll(declared);

                assertThat(unknown)
                        .as("%s defines these keys and nothing reads them. Either a field was "
                                + "renamed in Java and not in YAML, or they are left over from a "
                                + "removed feature. Editing them has no effect, which is worse than "
                                + "them being absent.", registration)
                        .isEmpty();
            }));
        }
        return tests;
    }

    @Test
    @DisplayName("every shipped config file is registered by something")
    void everyShippedFileIsRegistered() throws IOException {
        Set<String> registered = new TreeSet<>();
        for (Registration registration : registrations()) {
            registered.add(registration.path().toAbsolutePath().normalize().toString());
        }

        List<String> orphans = new ArrayList<>();
        Path gameConfig = repoRoot().resolve("game-config");
        try (Stream<Path> walk = Files.walk(gameConfig)) {
            walk.filter(path -> path.toString().endsWith(".yml"))
                    .filter(path -> SCANNED_FOLDERS.stream()
                            .noneMatch(folder -> path.startsWith(repoRoot().resolve(folder))))
                    .map(path -> path.toAbsolutePath().normalize().toString())
                    .filter(path -> !registered.contains(path))
                    .map(path -> repoRoot().relativize(Path.of(path)).toString())
                    .forEach(orphans::add);
        }

        assertThat(orphans)
                .as("these files ship but nothing loads them, so editing them does nothing")
                .isEmpty();
    }

    // ---------------------------------------------------------------- locating the repo

    private static Path repoRoot() {
        String override = System.getProperty("hs.gameConfigDir");
        if (override != null) {
            return Path.of(override).getParent();
        }
        Path directory = Path.of("").toAbsolutePath();
        while (directory != null && !Files.exists(directory.resolve("settings.gradle.kts"))) {
            directory = directory.getParent();
        }
        if (directory == null) {
            throw new IllegalStateException("could not find the repo root from " + Path.of("").toAbsolutePath());
        }
        return directory;
    }
}
