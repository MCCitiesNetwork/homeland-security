package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.democracyLib.api.config.ConfigFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Utility class for loading plugin configurations in a streamlined manner.
 * Reduces boilerplate code when loading multiple configuration files.
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * ConfigLoader loader = new ConfigLoader(plugin);
 * loader
 *     .load(ConfigFolder.GAME_CONFIGS, "config.yml", GeneratedConfig.class, config -> {
 *         this.myConfig = new MyConfig(config);
 *     })
 *     .load(ConfigFolder.TOOL_CONFIGS, "another.yml", GeneratedAnother.class, config -> {
 *         this.anotherConfig = new AnotherConfig(config);
 *     });
 *
 * CompletableFuture<Void> allLoaded = loader.loadAll();
 * }</pre>
 */
public class ConfigLoader {

    private final HomelandSecurity plugin;
    private final ComponentLogger logger;
    private final List<ConfigLoadTask<?>> tasks;

    public ConfigLoader(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.logger = plugin.getComponentLogger();
        this.tasks = new ArrayList<>();
    }

    /**
     * Registers a configuration to be loaded.
     *
     * @param folder         The folder where the config file is located
     * @param fileName       The name of the config file
     * @param generatedClass The generated config class to load
     * @param onLoad         Callback executed when the config is successfully loaded
     * @param <G>            The generated config type
     * @return This loader for chaining
     */
    public <G> ConfigLoader load(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<G> generatedClass,
            @NotNull Consumer<G> onLoad
    ) {
        tasks.add(new ConfigLoadTask<>(folder, fileName, generatedClass, onLoad, null));
        return this;
    }

    /**
     * Registers a configuration to be loaded with a config name for logging.
     *
     * @param folder         The folder where the config file is located
     * @param fileName       The name of the config file
     * @param generatedClass The generated config class to load
     * @param onLoad         Callback executed when the config is successfully loaded
     * @param configName     Human-readable name for logging purposes
     * @param <G>            The generated config type
     * @return This loader for chaining
     */
    public <G> ConfigLoader load(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<G> generatedClass,
            @NotNull Consumer<G> onLoad,
            @NotNull String configName
    ) {
        tasks.add(new ConfigLoadTask<>(folder, fileName, generatedClass, onLoad, configName));
        return this;
    }

    /**
     * Registers a configuration with a transformer that converts the generated config.
     *
     * @param folder         The folder where the config file is located
     * @param fileName       The name of the config file
     * @param generatedClass The generated config class to load
     * @param transformer    Function to transform the generated config to the target type
     * @param onLoad         Callback executed with the transformed config
     * @param <G>            The generated config type
     * @param <T>            The transformed config type
     * @return This loader for chaining
     */
    public <G, T> ConfigLoader loadAndTransform(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<G> generatedClass,
            @NotNull Function<G, T> transformer,
            @NotNull Consumer<T> onLoad
    ) {
        tasks.add(new ConfigLoadTask<>(folder, fileName, generatedClass,
                config -> onLoad.accept(transformer.apply(config)), null));
        return this;
    }

    /**
     * Registers a configuration with a transformer and a config name for logging.
     *
     * @param folder         The folder where the config file is located
     * @param fileName       The name of the config file
     * @param generatedClass The generated config class to load
     * @param transformer    Function to transform the generated config to the target type
     * @param onLoad         Callback executed with the transformed config
     * @param configName     Human-readable name for logging purposes
     * @param <G>            The generated config type
     * @param <T>            The transformed config type
     * @return This loader for chaining
     */
    public <G, T> ConfigLoader loadAndTransform(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<G> generatedClass,
            @NotNull Function<G, T> transformer,
            @NotNull Consumer<T> onLoad,
            @NotNull String configName
    ) {
        tasks.add(new ConfigLoadTask<>(folder, fileName, generatedClass,
                config -> onLoad.accept(transformer.apply(config)), configName));
        return this;
    }

    /**
     * Loads all registered configurations asynchronously.
     *
     * @return A CompletableFuture that completes when all configs are loaded
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public CompletableFuture<Void> loadAll() {
        StyledLog.debug(logger, "Config", "Starting config loading...");

        CompletableFuture<?>[] futures = tasks.stream()
                .map(task -> {
                    File configFile = new File(task.folder().getFolder(plugin), task.fileName());
                    String displayName = task.configName() != null ? task.configName() : task.fileName();

                    return ConfigFactory.loadOrCreateAsync(configFile, (Class) task.generatedClass())
                            .thenAccept(config -> {
                                ((Consumer) task.onLoad()).accept(config);
                                StyledLog.debug(logger, "Config", displayName + " config loaded.");
                            })
                            .exceptionally(ex -> {
                                StyledLog.error(logger, "Config", "Failed to load " + displayName + " config: " + ((Throwable) ex).getMessage());
                                return null;
                            });
                })
                .toArray(CompletableFuture[]::new);

        return CompletableFuture.allOf(futures)
                .thenRun(() -> StyledLog.info(logger, "Config", "All configurations loaded."));
    }

    private record ConfigLoadTask<G>(
            ConfigFolder folder,
            String fileName,
            Class<G> generatedClass,
            Consumer<G> onLoad,
            String configName
    ) {}
}

