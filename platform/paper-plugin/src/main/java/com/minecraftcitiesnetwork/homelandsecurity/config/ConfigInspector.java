package com.minecraftcitiesnetwork.homelandsecurity.config;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigKeys;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.YamlText;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Config-agnostic inspection: given any {@link ConfigManager.RegisteredConfig}, produces a syntax
 * check of the operator's file and a report of every key its type reads.
 * <p>
 * The keys come from the type's {@code @Setting} annotations, and each key's description from the
 * comment above it in the shipped file - the only place a setting is documented. Keys present in
 * the file but read by nothing are reported as unknown; keys the file lacks are reported as absent,
 * which after a load means the shipped value is in effect. A key written with nothing after it is
 * present, with the empty value, which is what the loader reads it as: it switches that setting off.
 */
public final class ConfigInspector {

    private final @NotNull BundledYaml files;

    public ConfigInspector(@NotNull BundledYaml files) {
        this.files = files;
    }

    /**
     * The full inspection result for one config file.
     *
     * @param name                   the registered config name
     * @param filePath               the file path on disk
     * @param fileExists             whether the file exists yet
     * @param syntaxError            the YAML parser error, or empty when the file parsed cleanly
     * @param fields                 one report per key the type reads
     * @param unknownKeys            keys present in the file that no declared key reads
     */
    public record ConfigInspection(
            @NotNull String name,
            @NotNull String filePath,
            boolean fileExists,
            @NotNull Optional<String> syntaxError,
            @NotNull List<FieldReport> fields,
            @NotNull List<String> unknownKeys
    ) {}

    /**
     * One key a config reads.
     *
     * @param key      the YAML key
     * @param typeName the Java type it is read as
     * @param comment  the comment above the key in the shipped file, empty when there is none
     * @param present  whether the key exists in the operator's file
     * @param value    the raw parsed value when present, an empty string for a key written blank, empty when absent
     */
    public record FieldReport(
            @NotNull String key,
            @NotNull String typeName,
            @NotNull String comment,
            boolean present,
            @NotNull Optional<Object> value
    ) {}

    /** Inspects the config off-thread: file IO and reflection never touch the main thread. */
    public @NotNull CompletableFuture<ConfigInspection> inspectAsync(@NotNull ConfigManager.RegisteredConfig config) {
        return CompletableFuture.supplyAsync(() -> inspect(config));
    }

    private @NotNull ConfigInspection inspect(@NotNull ConfigManager.RegisteredConfig config) {
        Path file = files.liveFile(config.resourcePath());
        boolean fileExists = Files.exists(file);

        CommentedConfigurationNode live = null;
        String liveText = "";
        Optional<String> syntaxError = Optional.empty();
        if (fileExists) {
            try {
                liveText = Files.readString(file, StandardCharsets.UTF_8);
                live = ConfigYaml.parse(liveText);
            } catch (ConfigurateException invalid) {
                syntaxError = Optional.ofNullable(invalid.getMessage());
            } catch (IOException io) {
                syntaxError = Optional.of("IO error: " + io.getMessage());
            }
        }

        Optional<String> shippedText;
        try {
            shippedText = files.shippedText(config.resourcePath());
        } catch (IOException unreadable) {
            shippedText = Optional.empty();
        }

        List<FieldReport> fields = new ArrayList<>();
        Set<String> expected = new LinkedHashSet<>();
        for (ConfigKeys.Key key : ConfigKeys.declared(config.type())) {
            expected.add(key.name());
            boolean present = false;
            Optional<Object> raw = Optional.empty();
            if (live != null && !live.node(key.name()).virtual()) {
                present = true;
                raw = Optional.ofNullable(live.node(key.name()).raw());
            } else if (live != null && YamlText.contains(liveText, List.of(key.name()))) {
                present = true;
                raw = Optional.of("");
            }
            fields.add(new FieldReport(
                    key.name(),
                    key.typeName(),
                    shippedText.map(text -> YamlText.commentFor(text, key.name())).orElse(""),
                    present,
                    raw));
        }

        List<String> unknownKeys = new ArrayList<>();
        if (live != null) {
            for (Object key : live.childrenMap().keySet()) {
                if (!expected.contains(String.valueOf(key))) {
                    unknownKeys.add(String.valueOf(key));
                }
            }
        }

        return new ConfigInspection(config.name(), file.toString(), fileExists, syntaxError, fields, unknownKeys);
    }
}
