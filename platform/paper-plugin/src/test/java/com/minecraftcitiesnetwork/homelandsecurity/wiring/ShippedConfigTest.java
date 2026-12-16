package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigFolder;
import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.ParticleNames;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigKeys;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigMapping;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.YamlText;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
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
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.assertj.core.api.Assertions;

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

    private static final Path PLUGIN_SOURCE = Modules.pluginSource();
    private static final Path RESOURCES = Modules.plugin().resolve("src/main/resources");

    /** Read by listing the folder rather than by registration: every file in it is a clue. */
    private static final String SCANNED_FOLDER = ConfigFolder.DRIVEN_CLUES.folderName();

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

    /**
     * Every public {@code @ConfigSerializable} type of the plugin, nested ones included. Public only, on purpose
     * (ClassGraph's default): the package-private fixtures of this test's own map check are config types that no
     * file reads, and would fail every rule here.
     */
    private static List<Class<?>> allConfigTypes() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("com.minecraftcitiesnetwork.homelandsecurity")
                .enableAnnotationInfo()
                .scan()) {
            return List.copyOf(scan.getClassesWithAnnotation("org.spongepowered.configurate.objectmapping.ConfigSerializable").loadClasses());
        }
    }

    private static Map<String, Class<?>> configTypes() {
        Map<String, Class<?>> index = new LinkedHashMap<>();
        for (Class<?> type : allConfigTypes()) {
            index.put(type.getSimpleName(), type);
        }
        return index;
    }

    private static String shipped(String resourcePath) throws IOException {
        Path file = RESOURCES.resolve(resourcePath);
        Assertions.assertThat(file).as("registered but not shipped in the jar").exists();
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

    /** What a shipped file and the type that reads it disagree on, by key path: top level and every section below it. */
    private record Gaps(List<String> missing, List<String> unread, List<String> undocumented) {
        Gaps() {
            this(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        }
    }

    /**
     * Walks the shipped file beside the type, through each section a type declares and each entry of a map
     * whose values are config types. A key written in a list item, and a map the file ships empty (the
     * {@code webhooks: {}} of the Discord file, whose example lives in its comment), have nothing here to
     * compare, so they are not checked. The name of a map's entry is the operator's, so it needs no comment.
     */
    private static Gaps gaps(CommentedConfigurationNode root, Class<?> type, String text) {
        Gaps gaps = new Gaps();
        walk(root, List.of(), type, text, gaps);
        return gaps;
    }

    private static void walk(CommentedConfigurationNode node, List<String> path, Class<?> root, String text, Gaps gaps) {
        Class<?> raw = ConfigKeys.typeAt(root, path).map(ConfigKeys::rawClass).orElse(Object.class);
        boolean section = ConfigKeys.isConfigType(raw);
        if (!section && !Map.class.isAssignableFrom(raw)) {
            return;
        }
        if (section) {
            Set<String> shipped = topLevelKeys(node);
            ConfigKeys.declared(raw).stream().map(ConfigKeys.Key::name).filter(name -> !shipped.contains(name))
                    .forEach(name -> gaps.missing().add(String.join(".", join(path, name))));
        }
        node.childrenMap().forEach((key, child) -> walkChild(child, join(path, String.valueOf(key)), section, root, text, gaps));
    }

    private static void walkChild(CommentedConfigurationNode child, List<String> childPath, boolean declaredKey, Class<?> root,
                                  String text, Gaps gaps) {
        if (ConfigKeys.typeAt(root, childPath).isEmpty()) {
            gaps.unread().add(String.join(".", childPath));
            return;
        }
        if (declaredKey && YamlText.commentFor(text, childPath).isBlank()) {
            gaps.undocumented().add(String.join(".", childPath));
        }
        walk(child, childPath, root, text, gaps);
    }

    @ConfigSerializable
    record MapEntry(@Setting("size") @Required @NotNull String size) {
    }

    @ConfigSerializable
    record MapRoot(@Setting("entries") @Required @NotNull Map<String, MapEntry> entries) {
    }

    @Test
    @DisplayName("the walk reads each entry of a map of config types: an entry's keys are checked, and its own name needs no comment")
    void theWalkReadsTheEntriesOfAMap() throws IOException {
        String text = """
                # The entries.
                entries:
                  alice:
                    # How big.
                    size: 'big'
                    extra: 'unread'
                  bob:
                    # No size here.
                    other: 1
                """;

        Gaps gaps = gaps(ConfigYaml.parse(text), MapRoot.class, text);

        Assertions.assertThat(gaps.missing()).containsExactly("entries.bob.size");
        Assertions.assertThat(gaps.unread()).containsExactlyInAnyOrder("entries.alice.extra", "entries.bob.other");
        Assertions.assertThat(gaps.undocumented()).isEmpty();
    }

    private static List<String> join(List<String> path, String key) {
        List<String> joined = new ArrayList<>(path);
        joined.add(key);
        return joined;
    }

    private static Class<?> typeOf(Registration registration, Map<String, Class<?>> types) {
        Class<?> type = types.get(registration.typeName());
        if (type == null) {
            Assertions.fail(registration.typeName() + " is registered for " + registration.resourcePath()
                    + " but is not a @ConfigSerializable type");
        }
        return type;
    }

    @Test
    @DisplayName("the registration table is still readable")
    void theRegistrationTableIsStillReadable() throws IOException {
        // Without this, a refactor of registerConfigs() makes every test below pass by matching
        // nothing - the worst outcome available.
        Assertions.assertThat(registrations())
                .as("ShippedConfigTest reads the config-to-file mapping out of registerConfigs() by pattern. It found too "
                        + "few entries, so the shape has changed and these tests are no longer checking the configs.")
                .hasSizeGreaterThan(60);
    }

    @Test
    @DisplayName("config.yml is registered with the others, so a reload applies it only when every file reads")
    void configYmlIsInTheRegistry() throws IOException {
        Assertions.assertThat(registrations())
                .extracting(Registration::resourcePath)
                .contains("config.yml");
    }

    @Test
    @DisplayName("messages.yml is registered with the others, so a reload applies its lines only when every file reads")
    void messagesYmlIsInTheRegistry() throws IOException {
        // The registration names a constant and a method reference, which registrations() cannot read.
        Assertions.assertThat(Files.readString(PLUGIN_SOURCE))
                .containsPattern("registerHiddenFile\\(ConfigFolder\\.ROOT,\\s*Messages\\.FILE,\\s*Messages::apply");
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
                        refusal -> Assertions.fail("the shipped file refuses its own value: " + refusal));
                Assertions.assertThat(value).isNotNull();
            }));
        }
        return tests;
    }

    /** A sound key: a text key with the word {@code sound} in it, such as {@code cuff-sound} or {@code sound-start}. */
    private static boolean namesASound(List<String> path, Class<?> type) {
        boolean text = ConfigKeys.typeAt(type, path).map(ConfigKeys::rawClass).filter(String.class::equals).isPresent();
        return text && Arrays.asList(path.getLast().split("-")).contains("sound");
    }

    @TestFactory
    @DisplayName("every sound a config type reads is one it names for the loader to check, and ships as a real sound")
    Collection<DynamicTest> everySoundIsChecked() throws IOException {
        Map<String, Class<?>> types = configTypes();
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                Class<?> type = typeOf(registration, types);
                List<String> sounds = ConfigKeys.keyPaths(type).stream()
                        .filter(path -> namesASound(path, type))
                        .map(path -> String.join(".", path))
                        .toList();
                if (sounds.isEmpty()) {
                    Assertions.assertThat(SoundSettings.class.isAssignableFrom(type)).as(type + " names no sound").isFalse();
                    return;
                }
                CommentedConfigurationNode node = ConfigYaml.parse(shipped(registration.resourcePath()));
                Object value = ConfigMapping.read(node, node.copy(), type, registration.resourcePath(), refusal -> { });
                Assertions.assertThat(value).as(type + " reads sounds, so it says which for the loader").isInstanceOf(SoundSettings.class);
                Map<String, String> named = ((SoundSettings) value).soundKeys();
                Assertions.assertThat(named.keySet()).as(type + ".soundKeys(), in the order the type reads them").containsExactlyElementsOf(sounds);
                Assertions.assertThat(named.values()).allSatisfy(sound -> Assertions.assertThat(SoundKeys.of(sound)).isPresent());
            }));
        }
        return tests;
    }

    /** A particle key: a text key with the word {@code particle} in it, such as {@code particle} or {@code firearm-tracer-particle}. */
    private static boolean namesAParticle(List<String> path, Class<?> type) {
        boolean text = ConfigKeys.typeAt(type, path).map(ConfigKeys::rawClass).filter(String.class::equals).isPresent();
        return text && Arrays.asList(path.getLast().split("-")).contains("particle");
    }

    @TestFactory
    @DisplayName("every particle a config type reads is one it names for the loader to check, and ships as a real particle")
    Collection<DynamicTest> everyParticleIsChecked() throws IOException {
        Map<String, Class<?>> types = configTypes();
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                Class<?> type = typeOf(registration, types);
                List<String> particles = ConfigKeys.keyPaths(type).stream()
                        .filter(path -> namesAParticle(path, type))
                        .map(path -> String.join(".", path))
                        .toList();
                if (particles.isEmpty()) {
                    Assertions.assertThat(ParticleNames.Settings.class.isAssignableFrom(type)).as(type + " names no particle").isFalse();
                    return;
                }
                CommentedConfigurationNode node = ConfigYaml.parse(shipped(registration.resourcePath()));
                Object value = ConfigMapping.read(node, node.copy(), type, registration.resourcePath(), refusal -> { });
                Assertions.assertThat(value).as(type + " reads particles, so it says which for the loader").isInstanceOf(ParticleNames.Settings.class);
                Map<String, String> named = ((ParticleNames.Settings) value).particleNames();
                Assertions.assertThat(named.keySet()).as(type + ".particleNames()").containsExactlyInAnyOrderElementsOf(particles);
                Assertions.assertThat(named.values()).allSatisfy(particle -> Assertions.assertThat(ParticleNames.of(particle)).isPresent());
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key a config type reads is in the file it ships, in every section")
    Collection<DynamicTest> everyDeclaredKeyIsShipped() throws IOException {
        Map<String, Class<?>> types = configTypes();
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                String text = shipped(registration.resourcePath());
                Assertions.assertThat(gaps(ConfigYaml.parse(text), typeOf(registration, types), text).missing())
                        .as("%s reads these keys and the shipped file does not define them, so no server - fresh or "
                                + "upgraded - is ever given a value for them.", registration.typeName())
                        .isEmpty();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key a shipped file defines is read by something, in every section")
    Collection<DynamicTest> everyShippedKeyIsRead() throws IOException {
        Map<String, Class<?>> types = configTypes();
        List<DynamicTest> tests = new ArrayList<>();
        for (Registration registration : registrations()) {
            tests.add(DynamicTest.dynamicTest(registration.toString(), () -> {
                String text = shipped(registration.resourcePath());
                Assertions.assertThat(gaps(ConfigYaml.parse(text), typeOf(registration, types), text).unread())
                        .as("%s defines these keys and nothing reads them. Either a setting was renamed in Java and "
                                + "not in the file, or it is left over from a removed feature. Editing them does nothing, "
                                + "which is worse than their being absent.", registration.resourcePath())
                        .isEmpty();
            }));
        }
        return tests;
    }

    @TestFactory
    @DisplayName("every key a shipped file defines is documented above it, in every section")
    Collection<DynamicTest> everyShippedKeyIsDocumented() throws IOException {
        Map<String, Class<?>> types = configTypes();
        Map<String, Class<?>> files = new TreeMap<>();
        for (Registration registration : registrations()) {
            files.put(registration.resourcePath(), typeOf(registration, types));
        }
        for (String clue : shippedClues()) {
            files.put(clue, DrivenItemClueSettings.class);
        }
        List<DynamicTest> tests = new ArrayList<>();
        files.forEach((resourcePath, type) -> tests.add(DynamicTest.dynamicTest(resourcePath, () -> {
            String text = shipped(resourcePath);
            Assertions.assertThat(gaps(ConfigYaml.parse(text), type, text).undocumented())
                    .as("%s: these keys have no comment above them. The comment in the shipped file is the only "
                            + "place a setting is explained, and it is copied into every server's file with the key.", resourcePath)
                    .isEmpty();
        })));
        return tests;
    }

    @Test
    @DisplayName("no two config types share a simple name, nested ones included")
    void noTwoConfigTypesShareASimpleName() {
        Map<String, List<String>> bySimpleName = allConfigTypes().stream().collect(Collectors.groupingBy(
                Class::getSimpleName, TreeMap::new, Collectors.mapping(Class::getName, Collectors.toList())));
        bySimpleName.values().removeIf(names -> names.size() < 2);
        Assertions.assertThat(bySimpleName)
                .as("the tests here, and the people reading them, find a config type by its simple name")
                .isEmpty();
    }

    private static List<String> configInterfacesOf(Class<?> type) {
        return Arrays.stream(type.getInterfaces())
                .filter(each -> each.getSimpleName().endsWith("Config"))
                .map(each -> each.getName() + " (implemented by " + type.getSimpleName() + ")")
                .toList();
    }

    @Test
    @DisplayName("a config type is named Settings, and implements no interface named Config")
    void configTypesAreNamedSettings() {
        List<String> misnamed = Stream.concat(
                allConfigTypes().stream()
                        .filter(type -> !type.getSimpleName().endsWith("Settings"))
                        .map(Class::getName),
                allConfigTypes().stream()
                        .flatMap(type -> configInterfacesOf(type).stream()))
                .toList();
        Assertions.assertThat(misnamed)
                .as("XConfig is only ever a class built from an XSettings, never what a file is read into or what that implements")
                .isEmpty();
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
        Assertions.assertThat(orphans).as("these files ship but nothing loads them, so editing them does nothing").isEmpty();
    }

    @Test
    @DisplayName("config.yml reads into PluginSettings with the values it ships")
    void configYmlMatchesPluginSettings() throws Exception {
        CommentedConfigurationNode node = ConfigYaml.parse(shipped("config.yml"));
        PluginSettings settings = ConfigMapping.read(node, node.copy(), PluginSettings.class, "config.yml",
                refusal -> Assertions.fail("the shipped config.yml refuses its own value: " + refusal));

        Assertions.assertThat(settings.mysql().enabled()).as("a server without a database does not run").isTrue();
        Assertions.assertThat(settings.logging().level()).isEqualTo("info");
        Assertions.assertThat(settings.audit().reportFile()).isEqualTo(PluginSettings.AuditSettings.DEFAULT_REPORT_FILE);
    }

    @Test
    @DisplayName("messages.yml ships and parses")
    void messagesYmlParses() throws Exception {
        Assertions.assertThat(ConfigYaml.parse(shipped("messages.yml")).childrenMap()).isNotEmpty();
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
                Assertions.assertThat(node.get(DrivenItemClueSettings.class)).isNotNull();
                Assertions.assertThat(topLevelKeys(node)).isEqualTo(declaredKeys(DrivenItemClueSettings.class));
            }));
        }
        return tests;
    }
}
