package com.minecraftcitiesnetwork.homelandsecurity.text;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;

/**
 * A key the container does not know renders as its own name: the player reads
 * {@code jail.released} in chat and nothing throws. So the constants and the shipped file are
 * held to each other, both ways.
 */
class MessageKeysTest {

    @Test
    @DisplayName("every key constant has a line in the shipped messages.yml")
    void everyDeclaredKeyIsInTheShippedFile() throws Exception {
        Set<String> shipped = shippedKeys();

        Assertions.assertThat(declaredKeys())
                .as("MessageKeys declares these, but messages.yml has no such line")
                .isSubsetOf(shipped);
    }

    @Test
    @DisplayName("every line in the shipped messages.yml has a key constant")
    void everyShippedKeyHasAConstant() throws Exception {
        Set<String> undeclared = new TreeSet<>(shippedKeys());
        undeclared.removeAll(declaredKeys());

        Assertions.assertThat(undeclared)
                .as("messages.yml has these lines, but MessageKeys has no constant for them")
                .isEmpty();
    }

    @Test
    @DisplayName("every key constant is read somewhere outside MessageKeys, by a qualified MessageKeys.NAME")
    void everyDeclaredKeyIsUsed() throws Exception {
        Set<String> referenced = new TreeSet<>();
        Matcher reference = Pattern.compile("MessageKeys\\.(\\w+)").matcher(mainSourcesWithoutMessageKeys());
        while (reference.find()) {
            referenced.add(reference.group(1));
        }
        List<String> declared = constants().stream().map(Field::getName).toList();

        Assertions.assertThat(declared)
                .as("these constants have a line in messages.yml, but no code reads them")
                .isSubsetOf(referenced);
    }

    /** A game-config template and the messages.yml line that stands in for it when it is blank. */
    private record Fallback(String key, String configFile, String configKey) {
    }

    private static final List<Fallback> FALLBACKS = List.of(
            new Fallback("bail.unavailable-result", "game-config/menu-config/jail/bail-menu.yml", "bails-disabled-minimessage"),
            new Fallback("bail.no-sentence", "game-config/menu-config/jail/bail-menu.yml", "not-jailed-minimessage"),
            new Fallback("tool.cuffed-cannot-fight-result", "game-config/tool-configs/handcuffs-config.yml", "cuffed-attack-blocked-minimessage"),
            new Fallback("tool.cuff-escape-cooldown", "game-config/tool-configs/handcuffs-config.yml", "escape-cooldown-minimessage"),
            new Fallback("tool.cuff-escape-failed", "game-config/tool-configs/handcuffs-config.yml", "escape-fail-minimessage"),
            new Fallback("tool.cuff-escape-succeeded", "game-config/tool-configs/handcuffs-config.yml", "escape-success-minimessage"),
            new Fallback("tool.cuff-escape-officer-alert", "game-config/tool-configs/handcuffs-config.yml", "escape-officer-alert-minimessage"),
            new Fallback("help.no-commands", "game-config/help-config.yml", "no-commands-minimessage"),
            new Fallback("help.header-result", "game-config/help-config.yml", "header-minimessage"),
            new Fallback("help.line", "game-config/help-config.yml", "line-minimessage"));

    @Test
    @DisplayName("a fallback line carries the prefix exactly when the template it stands in for does")
    void fallbackPrefixMatchesTemplate() throws Exception {
        ConfigurationNode lines = shippedMessages();
        List<String> mismatched = new ArrayList<>();
        for (Fallback fallback : FALLBACKS) {
            String template = resourceNode(fallback.configFile()).node(fallback.configKey()).getString();
            String line = lines.node((Object[]) fallback.key().split("\\.")).getString();
            Assertions.assertThat(template).as(fallback.configFile() + " " + fallback.configKey()).isNotNull();
            Assertions.assertThat(line).as(fallback.key()).isNotNull();
            if (template.startsWith("<prefix>") != line.startsWith("<prefix>")) {
                mismatched.add(fallback.key());
            }
        }

        Assertions.assertThat(mismatched)
                .as("a fallback shown on its own in chat must open with <prefix> when its template does, and not otherwise")
                .isEmpty();
    }

    @Test
    @DisplayName("a fallback with the prefix is never read with Messages.withoutPrefix, which would drop it")
    void aPrefixedFallbackKeepsItsPrefix() throws Exception {
        ConfigurationNode lines = shippedMessages();
        String sources = mainSourcesWithoutMessageKeys();
        List<String> wrong = new ArrayList<>();
        for (Fallback fallback : FALLBACKS) {
            boolean prefixed = lines.node((Object[]) fallback.key().split("\\.")).getString("").startsWith("<prefix>");
            String constant = constantNamed(fallback.key());
            if (prefixed && Pattern.compile("Messages\\s*\\.\\s*withoutPrefix\\(\\s*MessageKeys\\." + constant + "\\b").matcher(sources).find()) {
                wrong.add(fallback.key() + " is read with Messages.withoutPrefix");
            }
        }

        Assertions.assertThat(wrong).isEmpty();
    }

    private static String constantNamed(String key) throws IllegalAccessException {
        for (Field field : constants()) {
            if (key.equals(field.get(null))) {
                return field.getName();
            }
        }
        throw new AssertionError("no constant for " + key);
    }

    private static List<Field> constants() {
        List<Field> constants = new ArrayList<>();
        for (Field field : MessageKeys.class.getDeclaredFields()) {
            if (Modifier.isPublic(field.getModifiers()) && Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
                constants.add(field);
            }
        }
        return constants;
    }

    private static String mainSourcesWithoutMessageKeys() throws IOException {
        StringBuilder text = new StringBuilder();
        for (Path root : Modules.mainJava()) {
            text.append(sourcesWithoutMessageKeys(root));
        }
        Assertions.assertThat(text.length()).as("the walk found the sources of every module").isGreaterThan(100_000);
        return text.toString();
    }

    /** The text of every source under one module's folder but MessageKeys. Fails on a folder with none. */
    private static String sourcesWithoutMessageKeys(Path root) throws IOException {
        StringBuilder text = new StringBuilder();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !path.getFileName().toString().equals("MessageKeys.java")).toList()) {
                text.append(Files.readString(file)).append('\n');
            }
        }
        Assertions.assertThat(text.length()).as("sources under %s", root).isPositive();
        return text.toString();
    }

    private static ConfigurationNode shippedMessages() throws IOException {
        return resourceNode("messages.yml");
    }

    private static ConfigurationNode resourceNode(String path) throws IOException {
        try (InputStream stream = MessageKeysTest.class.getResourceAsStream("/" + path)) {
            Assertions.assertThat(stream).as(path + " ships in the jar").isNotNull();
            return ConfigYaml.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static Set<String> declaredKeys() throws IllegalAccessException {
        Set<String> keys = new TreeSet<>();
        for (Field field : constants()) {
            keys.add((String) field.get(null));
        }
        Assertions.assertThat(keys).as("the reflection walk found the constants").hasSizeGreaterThan(300);
        return keys;
    }

    /** Every leaf of the shipped file as a dotted path, without the prefix every line shares. */
    private static Set<String> shippedKeys() throws IOException {
        String text;
        try (InputStream stream = MessageKeysTest.class.getResourceAsStream("/messages.yml")) {
            Assertions.assertThat(stream).as("messages.yml ships in the jar").isNotNull();
            text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        Set<String> keys = new TreeSet<>();
        collect(ConfigYaml.parse(text), new ArrayList<>(), keys);
        keys.remove("prefix");
        Assertions.assertThat(keys).as("the walk found the shipped lines").hasSizeGreaterThan(300);
        return keys;
    }

    private static void collect(ConfigurationNode node, List<String> path, Set<String> keys) {
        if (!node.isMap()) {
            keys.add(String.join(".", path));
            return;
        }
        for (Map.Entry<Object, ? extends ConfigurationNode> child : node.childrenMap().entrySet()) {
            path.add(String.valueOf(child.getKey()));
            collect(child.getValue(), path, keys);
            path.removeLast();
        }
    }
}
