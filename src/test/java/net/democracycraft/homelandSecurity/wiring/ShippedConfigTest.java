package net.democracycraft.homelandSecurity.wiring;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigFolder;
import net.democracycraft.homelandSecurity.internal.data.config.PluginSettings;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigKeys;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigMapping;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigYaml;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.YamlKeyInserter;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemClueSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Checks every config file the plugin ships against the type that reads it, the way Realty's
 * {@code TaxesConfigTest} checks its {@code taxes.yml}: loads the packaged file exactly as the plugin
 * does and asserts it still means what it says.
 * <p>
 * The shipped file is now the whole default. A fresh server gets it byte for byte, and an upgraded
 * one gets every key it lacks copied from it - so a key the type reads that the file does not ship
 * reaches nobody, and a key the file ships that nothing reads is a setting that does nothing. The
 * comment above each key is the only place the setting is documented, so a key without one is an
 * operator left guessing.
 */
class ShippedConfigTest {

    /**
     * The only place a config type is tied to its file is {@code registerConfigs()}, and every entry
     * there captures {@code this} in a lambda, so a test cannot call it. Read as text instead.
     */
    private static final Pattern REGISTRATION = Pattern.compile(
            "ConfigFolder\\.([A-Z_]+)\\s*,\\s*\"([^\"]+\\.yml)\"\\s*,\\s*(\\w+)\\.class");

    private static final Path PLUGIN_SOURCE = Path.of("src/main/java/net/democracycraft/homelandSecurity/HomelandSecurity.java");
    private static final Path RESOURCES = Path.of("src/main/resources");

    /** Read by listing the folder rather than by registration: every file in it is a clue. */
    private static final String SCANNED_FOLDER = ConfigFolder.DRIVEN_CLUES.getFolderName();

    private record Registration(ConfigFolder folder, String fileName, String typeName) {
        String resourcePath() {
            return folder.resourcePath(fileName);
        }

        @Override
        public String toString() {
            return resourcePath() + " -> " + typeName;
        }
    }

    private static List<Registration> registrations() throws IOException {
        Map<String, ConfigFolder> folders = Arrays.stream(ConfigFolder.values())
                .collect(Collectors.toMap(Enum::name, folder -> folder));
        Matcher matcher = REGISTRATION.matcher(Files.readString(PLUGIN_SOURCE));
        Set<Registration> found = new LinkedHashSet<>();
        while (matcher.find()) {
            found.add(new Registration(folders.get(matcher.group(1)), matcher.group(2), matcher.group(3)));
        }
        return List.copyOf(found);
    }

    private static Map<String, Class<?>> configTypes() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("net.democracycraft.homelandSecurity")
                .enableAnnotationInfo()
                .scan()) {
            Map<String, Class<?>> index = new LinkedHashMap<>();
            for (Class<?> type : scan.getClassesWithAnnotation("org.spongepowered.configurate.objectmapping.ConfigSerializable").loadClasses()) {
                index.put(type.getSimpleName(), type);
            }
            return index;
        }
    }

    private static String shipped(String resourcePath) throws IOException {
        Path file = RESOURCES.resolve(resourcePath);
        assertThat(file).as("registered but not shipped in the jar").exists();
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    private static Set<String> topLevelKeys(CommentedConfigurationNode node) {
        Set<String> keys = new TreeSet<>();
        node.childrenMap().keySet().forEach(key -> keys.add(String.valueOf(key)));
        return keys;
    }

    private static Set<String> declaredKeys(Class<?> type) {
        Set<String> keys = new TreeSet<>();
        ConfigKeys.declared(type).forEach(key -> keys.add(key.name()));
        return keys;
    }

    private static Class<?> typeOf(Registration registration, Map<String, Class<?>> types) {
        Class<?> type = types.get(registration.typeName());
        if (type == null) {
            fail(registration.typeName() + " is registered for " + registration.resourcePath()
                    + " but is not a @ConfigSerializable type");
        }
        return type;
    }

    @Test
    @DisplayName("the registration table is still readable")
    void theRegistrationTableIsStillReadable() throws IOException {
        // Without this, a refactor of registerConfigs() makes every test below pass by matching
        // nothing - the worst outcome available.
        assertThat(registrations())
                .as("ShippedConfigTest reads the config-to-file mapping out of registerConfigs() by pattern. It found too "
                        + "few entries, so the shape has changed and these tests are no longer checking the configs.")
                .hasSizeGreaterThan(60);
    }

    @TestFactory
    @DisplayName("every registered file ships, parses and reads into its type")
    Collection<DynamicTest> everyRegisteredFileReads() throws IOException {
        Map<String, Class<?>> types = configTypes();
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                CommentedConfigurationNode node = ConfigYaml.parse(shipped(registration.resourcePath()));
                Object value = ConfigMapping.read(node, node.copy(), typeOf(registration, types), registration.resourcePath(),
                        refusal -> fail("the shipped file refuses its own value: " + refusal));
                assertThat(value).isNotNull();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key a config type reads is in the file it ships")
    Collection<DynamicTest> everyDeclaredKeyIsShipped() throws IOException {
        Map<String, Class<?>> types = configTypes();
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                Set<String> missing = declaredKeys(typeOf(registration, types));
                missing.removeAll(topLevelKeys(ConfigYaml.parse(shipped(registration.resourcePath()))));
                assertThat(missing)
                        .as("%s reads these keys and the shipped file does not define them, so no server - fresh or "
                                + "upgraded - is ever given a value for them.", registration.typeName())
                        .isEmpty();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key a shipped file defines is read by something")
    Collection<DynamicTest> everyShippedKeyIsRead() throws IOException {
        Map<String, Class<?>> types = configTypes();
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                Set<String> unread = topLevelKeys(ConfigYaml.parse(shipped(registration.resourcePath())));
                unread.removeAll(declaredKeys(typeOf(registration, types)));
                assertThat(unread)
                        .as("%s defines these keys and nothing reads them. Either a setting was renamed in Java and "
                                + "not in the file, or it is left over from a removed feature. Editing them does nothing, "
                                + "which is worse than their being absent.", registration.resourcePath())
                        .isEmpty();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key a shipped file defines is documented above it")
    Collection<DynamicTest> everyShippedKeyIsDocumented() throws IOException {
        List<DynamicTest> tests = new ArrayList<>();
        Set<String> files = new TreeSet<>();
        for (Registration registration : registrations()) {
            files.add(registration.resourcePath());
        }
        files.addAll(shippedClues());
        for (String resourcePath : files) {
            tests.add(DynamicTest.dynamicTest(resourcePath, () -> {
                String text = shipped(resourcePath);
                List<String> undocumented = new ArrayList<>();
                for (String key : topLevelKeys(ConfigYaml.parse(text))) {
                    if (YamlKeyInserter.commentFor(text, key).isBlank()) {
                        undocumented.add(key);
                    }
                }
                assertThat(undocumented)
                        .as("%s: these keys have no comment above them. The comment in the shipped file is the only "
                                + "place a setting is explained, and it is copied into every server's file with the key.", resourcePath)
                        .isEmpty();
            }));
        }
        return tests;
    }

    @Test
    @DisplayName("every shipped config file is loaded by something")
    void everyShippedFileIsRegistered() throws IOException {
        Set<String> registered = new TreeSet<>();
        for (Registration registration : registrations()) {
            registered.add(registration.resourcePath());
        }
        List<String> orphans = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(RESOURCES.resolve("game-config"))) {
            walk.filter(path -> path.toString().endsWith(".yml"))
                    .map(path -> RESOURCES.relativize(path).toString().replace('\\', '/'))
                    .filter(path -> !path.startsWith(SCANNED_FOLDER + "/"))
                    .filter(path -> !registered.contains(path))
                    .forEach(orphans::add);
        }
        assertThat(orphans).as("these files ship but nothing loads them, so editing them does nothing").isEmpty();
    }

    @Test
    @DisplayName("config.yml reads into PluginSettings, every section key for key")
    void configYmlMatchesPluginSettings() throws Exception {
        CommentedConfigurationNode node = ConfigYaml.parse(shipped("config.yml"));
        PluginSettings settings = ConfigMapping.read(node, node.copy(), PluginSettings.class, "config.yml",
                refusal -> fail("the shipped config.yml refuses its own value: " + refusal));

        assertThat(topLevelKeys(node)).isEqualTo(declaredKeys(PluginSettings.class));
        assertThat(topLevelKeys(node.node("mysql"))).isEqualTo(declaredKeys(PluginSettings.MysqlSettings.class));
        assertThat(topLevelKeys(node.node("display"))).isEqualTo(declaredKeys(PluginSettings.DisplaySettings.class));
        assertThat(topLevelKeys(node.node("logging"))).isEqualTo(declaredKeys(PluginSettings.LoggingSettings.class));
        assertThat(settings.mysql().enabled()).as("a server without a database does not run").isTrue();
        assertThat(settings.logging().level()).isEqualTo("info");
    }

    @Test
    @DisplayName("messages.yml ships and parses")
    void messagesYmlParses() throws Exception {
        assertThat(ConfigYaml.parse(shipped("messages.yml")).childrenMap()).isNotEmpty();
    }

    private static List<String> shippedClues() throws IOException {
        try (Stream<Path> files = Files.list(RESOURCES.resolve(SCANNED_FOLDER))) {
            return files.filter(path -> path.toString().endsWith(".yml"))
                    .map(path -> SCANNED_FOLDER + "/" + path.getFileName())
                    .sorted()
                    .toList();
        }
    }

    @TestFactory
    @DisplayName("every shipped clue reads, and defines exactly the keys a clue reads")
    Collection<DynamicTest> everyShippedClueReads() throws IOException {
        List<DynamicTest> tests = new ArrayList<>();
        for (String resourcePath : shippedClues()) {
            tests.add(DynamicTest.dynamicTest(resourcePath, () -> {
                CommentedConfigurationNode node = ConfigYaml.parse(shipped(resourcePath));
                assertThat(node.get(DrivenItemClueSettings.class)).isNotNull();
                assertThat(topLevelKeys(node)).isEqualTo(declaredKeys(DrivenItemClueSettings.class));
            }));
        }
        return tests;
    }
}
