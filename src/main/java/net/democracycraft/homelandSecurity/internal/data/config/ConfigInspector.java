package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.homelandSecurity.internal.data.config.yaml.BundledYaml;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigKeys;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigYaml;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.YamlKeyInserter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Config-agnostic inspection: given any {@link ConfigManager.RegisteredConfig}, produces a syntax
 * check of the operator's file and a report of every key its type reads.
 * <p>
 * The keys come from the type's {@code @Setting} annotations, and each key's description from the
 * comment above it in the shipped file - the only place a setting is documented. Keys present in
 * the file but read by nothing are reported as unknown; keys the file lacks are reported as absent,
 * which after a load means the shipped value is in effect.
 */
public final class ConfigInspector {

    private final BundledYaml files;

    public ConfigInspector(@NotNull BundledYaml files) {
        this.files = files;
    }

    /**
     * The full inspection result for one config file.
     *
     * @param name                   the registered config name
     * @param filePath               the file path on disk
     * @param fileExists             whether the file exists yet
     * @param syntaxError            the YAML parser error, or null when the file parsed cleanly
     * @param fields                 one report per key the type reads
     * @param unknownKeys            keys present in the file that no declared key reads
     */
    public record ConfigInspection(
            @NotNull String name,
            @NotNull String filePath,
            boolean fileExists,
            @Nullable String syntaxError,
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
     * @param value    the raw parsed value when present, null otherwise
     */
    public record FieldReport(
            @NotNull String key,
            @NotNull String typeName,
            @NotNull String comment,
            boolean present,
            @Nullable Object value
    ) {}

    /** Inspects the config off-thread: file IO and reflection never touch the main thread. */
    public @NotNull CompletableFuture<ConfigInspection> inspectAsync(@NotNull ConfigManager.RegisteredConfig config) {
        return CompletableFuture.supplyAsync(() -> inspect(config));
    }

    private @NotNull ConfigInspection inspect(@NotNull ConfigManager.RegisteredConfig config) {
        Path file = files.liveFile(config.resourcePath());
        boolean fileExists = Files.exists(file);

        CommentedConfigurationNode live = null;
        String syntaxError = null;
        if (fileExists) {
            try {
                live = ConfigYaml.parse(Files.readString(file, StandardCharsets.UTF_8));
            } catch (ConfigurateException invalid) {
                syntaxError = invalid.getMessage();
            } catch (IOException io) {
                syntaxError = "IO error: " + io.getMessage();
            }
        }

        String shippedText;
        try {
            shippedText = files.shippedText(config.resourcePath());
        } catch (IOException unreadable) {
            shippedText = null;
        }

        List<FieldReport> fields = new ArrayList<>();
        Set<String> expected = new LinkedHashSet<>();
        for (ConfigKeys.Key key : ConfigKeys.declared(config.type())) {
            expected.add(key.name());
            boolean present = live != null && !live.node(key.name()).virtual();
            fields.add(new FieldReport(
                    key.name(),
                    key.typeName(),
                    shippedText == null ? "" : YamlKeyInserter.commentFor(shippedText, key.name()),
                    present,
                    present ? live.node(key.name()).raw() : null));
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
