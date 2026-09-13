package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.homelandSecurity.internal.data.config.yaml.BundledYaml;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigMapping;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Central registry of every plugin configuration.
 * <p>
 * Configs are registered once - folder, file, the {@code @ConfigSerializable} type the file reads
 * into, and the callback that stores it - and {@link #reloadAll()} then loads the whole registry, so
 * loading and reloading always cover the same set. Each file ships in the jar; see {@link BundledYaml}
 * for how the operator's copy is seeded and kept complete. The registry is also what powers
 * {@code /hs admin config}: it knows every config by name and which type reads it.
 */
public class ConfigManager {

    /**
     * One registered configuration file.
     *
     * @param name     unique human-readable name, used for logs and the admin command
     * @param folder   the folder the file lives in, inside the jar and under the data folder alike
     * @param fileName the YAML file name
     * @param type     the {@code @ConfigSerializable} type the file is read into
     * @param onLoad   callback that stores what was read, after any transform
     */
    public record RegisteredConfig(
            @NotNull String name,
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<?> type,
            @NotNull Consumer<Object> onLoad
    ) {
        public @NotNull String resourcePath() {
            return folder.resourcePath(fileName);
        }
    }

    private final ComponentLogger logger;
    private final BundledYaml files;
    private final Map<String, RegisteredConfig> configs = new LinkedHashMap<>();

    public ConfigManager(@NotNull ComponentLogger logger, @NotNull BundledYaml files) {
        this.logger = logger;
        this.files = files;
    }

    /** Registers a configuration whose consumers take the type the file reads into. */
    @SuppressWarnings("unchecked")
    public <T> @NotNull ConfigManager register(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<T> type,
            @NotNull Consumer<T> onLoad,
            @NotNull String name
    ) {
        String key = name.toLowerCase(Locale.ROOT);
        if (configs.containsKey(key)) {
            throw new IllegalArgumentException("A config named '" + name + "' is already registered.");
        }
        configs.put(key, new RegisteredConfig(name, folder, fileName, type, config -> onLoad.accept((T) config)));
        return this;
    }

    /**
     * Registers a configuration that is read into one type and handed on as another - a settings
     * record wrapped in the object the plugin actually uses, the way Realty builds {@code RealtyTags}
     * out of {@code RegionTagSettings}.
     */
    public <T, R> @NotNull ConfigManager registerTransform(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<T> type,
            @NotNull Function<T, R> transformer,
            @NotNull Consumer<R> onLoad,
            @NotNull String name
    ) {
        return register(folder, fileName, type, config -> onLoad.accept(transformer.apply(config)), name);
    }

    /**
     * Loads (or reloads) every registered configuration off the main thread. A config that cannot
     * be loaded is reported and left as it was; the others still load.
     */
    public @NotNull CompletableFuture<Void> reloadAll() {
        StyledLog.debug(logger, "Config", "Starting config loading...");
        // One task for the whole registry: every file is small, and a task per file would put dozens
        // of blocking reads on the common pool that every other plugin's futures share.
        List<RegisteredConfig> registered = List.copyOf(configs.values());
        return CompletableFuture.runAsync(() -> registered.forEach(this::load))
                .thenRun(() -> StyledLog.info(logger, "Config", "All configurations loaded."));
    }

    /**
     * Reads one shipped file straight away and throws when it cannot: seeds and completes the
     * operator's copy, reports what that did, and refuses a bad value one key at a time. Every
     * registered config is read through this, and so is each file read outside the registry - the
     * police regions during {@code onLoad}, when WorldGuard still accepts flags, {@code config.yml}
     * before anything else, and the shipped driven clues.
     */
    public static <T> @NotNull T readNow(
            @NotNull BundledYaml files,
            @NotNull ComponentLogger logger,
            @NotNull String resourcePath,
            @NotNull Class<T> type
    ) throws IOException {
        BundledYaml.Loaded loaded = files.load(resourcePath);
        report(logger, loaded);
        return ConfigMapping.read(loaded.node(), loaded.shipped(), type, loaded.resourcePath(),
                refusal -> StyledLog.warn(logger, "Config", refusal));
    }

    private void load(@NotNull RegisteredConfig config) {
        try {
            config.onLoad().accept(readNow(files, logger, config.resourcePath(), config.type()));
            StyledLog.debug(logger, "Config", config.name() + " config loaded.");
        } catch (Exception failure) {
            StyledLog.error(logger, "Config", "Failed to load " + config.name() + " config ("
                    + config.resourcePath() + "): " + failure.getMessage());
        }
    }

    /** Tells the operator what loading did to their file, when it did anything worth knowing. */
    public static void report(@NotNull ComponentLogger logger, @NotNull BundledYaml.Loaded loaded) {
        String path = loaded.resourcePath();
        if (loaded.unreadable() != null) {
            StyledLog.error(logger, "Config", path + " is not valid YAML, so the shipped settings are in use until it is "
                    + "fixed. The shipped file is at " + BundledYaml.REFERENCE_DIRECTORY + "/" + path + ". " + loaded.unreadable());
            return;
        }
        if (loaded.seeded()) {
            StyledLog.debug(logger, "Config", path + " created from the shipped defaults.");
        }
        if (!loaded.added().isEmpty()) {
            StyledLog.info(logger, "Config", path + ": added " + loaded.added().size()
                    + " new setting(s) with their shipped values: " + String.join(", ", loaded.added()));
        }
        if (!loaded.unwritten().isEmpty()) {
            StyledLog.warn(logger, "Config", path + ": " + String.join(", ", loaded.unwritten())
                    + " are in effect with their shipped values but could not be written into the file. Copy them from "
                    + BundledYaml.REFERENCE_DIRECTORY + "/" + path + " to change them.");
        }
    }

    /** The files every config is loaded from, for the admin inspector. */
    public @NotNull BundledYaml files() {
        return files;
    }

    /** Gets the names of every registered config, sorted alphabetically. Tab-completion source. */
    public @NotNull List<String> getConfigNames() {
        List<String> names = new ArrayList<>(configs.size());
        for (RegisteredConfig entry : configs.values()) {
            names.add(entry.name());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** Looks a registered config up by name, case-insensitively. */
    public @NotNull Optional<RegisteredConfig> getConfig(@NotNull String name) {
        return Optional.ofNullable(configs.get(name.toLowerCase(Locale.ROOT)));
    }
}
