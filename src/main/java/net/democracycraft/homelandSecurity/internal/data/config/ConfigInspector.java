package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Config-agnostic inspection: given any {@link ConfigManager.RegisteredConfig}, produces a syntax
 * check of the YAML file and a report of every field the config declares.
 * <p>
 * Works for every config the same way: the YAML is parsed with a strict loader (so malformed files
 * surface the parser error instead of being silently swallowed), and the expected keys come from
 * reflecting over the {@code @ConfigValue} annotations of the hand-written config class, walking
 * the class hierarchy the same way the annotation processor does. Keys present in the file but not
 * declared by any field are reported as unknown; declared fields absent from the file are reported
 * as missing, which is the framework's silent null/0/false trap.
 */
public final class ConfigInspector {

    private final HomelandSecurity plugin;

    public ConfigInspector(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    /**
     * The full inspection result for one config file.
     *
     * @param name                   the registered config name
     * @param filePath               the file path on disk
     * @param fileExists             whether the file exists yet
     * @param syntaxError            the YAML parser error, or null when the file parsed cleanly
     * @param fieldMetadataAvailable whether the annotated source class could be reflected; when
     *                               false, {@code fields} holds a raw dump of the file's keys
     * @param fields                 one report per declared field (or raw key)
     * @param unknownKeys            keys present in the file that no declared field reads
     */
    public record ConfigInspection(
            @NotNull String name,
            @NotNull String filePath,
            boolean fileExists,
            @Nullable String syntaxError,
            boolean fieldMetadataAvailable,
            @NotNull List<FieldReport> fields,
            @NotNull List<String> unknownKeys
    ) {}

    /**
     * One declared field of a config.
     *
     * @param key      the YAML key the field reads
     * @param typeName the Java type of the backing field
     * @param comment  the {@code @ConfigValue} comment, empty when unavailable
     * @param present  whether the key exists in the file; a missing key loads silently as
     *                 null, 0 or false
     * @param value    the raw parsed value when present, null otherwise
     */
    public record FieldReport(
            @NotNull String key,
            @NotNull String typeName,
            @NotNull String comment,
            boolean present,
            @Nullable Object value
    ) {}

    /**
     * Inspects the config off-thread: file IO and reflection never touch the main thread.
     */
    public @NotNull CompletableFuture<ConfigInspection> inspectAsync(@NotNull ConfigManager.RegisteredConfig config) {
        return CompletableFuture.supplyAsync(() -> inspect(config));
    }

    private @NotNull ConfigInspection inspect(@NotNull ConfigManager.RegisteredConfig config) {
        File file = new File(config.folder().getFolder(plugin), config.fileName());
        boolean fileExists = file.exists();

        YamlConfiguration yaml = new YamlConfiguration();
        String syntaxError = null;
        if (fileExists) {
            try {
                yaml.load(file);
            } catch (InvalidConfigurationException invalid) {
                syntaxError = invalid.getMessage();
            } catch (IOException io) {
                syntaxError = "IO error: " + io.getMessage();
            }
        }

        boolean yamlReadable = fileExists && syntaxError == null;
        boolean metadataAvailable = config.annotatedClass() != null;

        List<FieldReport> fields = new ArrayList<>();
        Set<String> expectedKeys = new LinkedHashSet<>();

        if (metadataAvailable) {
            for (Class<?> cls = config.annotatedClass(); cls != null && cls != Object.class; cls = cls.getSuperclass()) {
                for (Field field : cls.getDeclaredFields()) {
                    ConfigValue configValue = field.getAnnotation(ConfigValue.class);
                    if (configValue == null) {
                        continue;
                    }
                    String key = configValue.fieldName();
                    if (!expectedKeys.add(key)) {
                        continue; // a subclass already declared this key
                    }
                    boolean present = yamlReadable && yaml.contains(key);
                    fields.add(new FieldReport(
                            key,
                            field.getType().getSimpleName(),
                            configValue.comment(),
                            present,
                            present ? yaml.get(key) : null
                    ));
                }

                // The processor also honors @ConfigValue on interface METHODS (tool and minigame
                // config interfaces); getMethods() covers super-interfaces transitively.
                for (Class<?> iface : cls.getInterfaces()) {
                    for (Method method : iface.getMethods()) {
                        ConfigValue configValue = method.getAnnotation(ConfigValue.class);
                        if (configValue == null) {
                            continue;
                        }
                        String key = configValue.fieldName();
                        if (!expectedKeys.add(key)) {
                            continue; // a field or another interface already declared this key
                        }
                        boolean present = yamlReadable && yaml.contains(key);
                        fields.add(new FieldReport(
                                key,
                                method.getReturnType().getSimpleName(),
                                configValue.comment(),
                                present,
                                present ? yaml.get(key) : null
                        ));
                    }
                }
            }
        } else if (yamlReadable) {
            // No field metadata: fall back to a raw dump of every leaf key in the file.
            for (String key : yaml.getKeys(true)) {
                if (yaml.isConfigurationSection(key)) {
                    continue;
                }
                fields.add(new FieldReport(key, "?", "", true, yaml.get(key)));
            }
        }

        List<String> unknownKeys = new ArrayList<>();
        if (yamlReadable && metadataAvailable) {
            for (String key : yaml.getKeys(true)) {
                if (yaml.isConfigurationSection(key)) {
                    continue;
                }
                if (!expectedKeys.contains(key)) {
                    unknownKeys.add(key);
                }
            }
        }

        return new ConfigInspection(
                config.name(),
                file.getPath(),
                fileExists,
                syntaxError,
                metadataAvailable,
                fields,
                unknownKeys
        );
    }
}
