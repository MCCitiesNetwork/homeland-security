package com.minecraftcitiesnetwork.homelandsecurity.config;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigMapping;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.io.IOException;
import java.io.Serial;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;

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
     * @param prepare  turns what was read into what is stored; may throw, and runs before anything
     *                 is stored
     * @param store    stores the prepared value; runs only once every config has been prepared
     */
    public record RegisteredConfig(
            @NotNull String name,
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<?> type,
            @NotNull Function<Object, Object> prepare,
            @NotNull Consumer<Object> store
    ) {
        public @NotNull String resourcePath() {
            return folder.resourcePath(fileName);
        }
    }

    private final @NotNull Logger logger;
    private final @NotNull BundledYaml files;
    /** Runs one task on the server's main thread, where every loaded config is stored at once. */
    private final @NotNull Executor mainThread;
    private final @NotNull Map<String, RegisteredConfig> configs = new LinkedHashMap<>();

    /** Loaded with the rest but kept out of the inspector: {@code config.yml} holds the database password. */
    private final @NotNull Map<String, RegisteredConfig> hidden = new LinkedHashMap<>();

    /** Loaded with the rest, after the files: what {@link #registerPrepared} was given. */
    private final @NotNull Map<String, Part> prepared = new LinkedHashMap<>();

    public ConfigManager(@NotNull Logger logger, @NotNull BundledYaml files, @NotNull Executor mainThread) {
        this.logger = logger;
        this.files = files;
        this.mainThread = mainThread;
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
        return add(true, new RegisteredConfig(name, folder, fileName, type, config -> config,
                config -> onLoad.accept((T) config)));
    }

    /**
     * Registers a configuration that is read into one type and handed on as another - a settings
     * record wrapped in the object the plugin actually uses, the way Realty builds {@code RealtyTags}
     * out of {@code RegionTagSettings}.
     */
    @SuppressWarnings("unchecked")
    public <T, R> @NotNull ConfigManager registerTransform(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<T> type,
            @NotNull Function<T, R> transformer,
            @NotNull Consumer<R> onLoad,
            @NotNull String name
    ) {
        return add(true, new RegisteredConfig(name, folder, fileName, type,
                config -> transformer.apply((T) config), prepared -> onLoad.accept((R) prepared)));
    }

    /**
     * Registers a file that is loaded with every other one, so a reload applies it only when all of
     * them read, but that {@code /hs admin config} neither lists nor shows. For {@code config.yml},
     * which holds the database password.
     */
    @SuppressWarnings("unchecked")
    public <T, R> @NotNull ConfigManager registerHidden(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<T> type,
            @NotNull Function<T, R> transformer,
            @NotNull Consumer<R> onLoad,
            @NotNull String name
    ) {
        return add(false, new RegisteredConfig(name, folder, fileName, type,
                config -> transformer.apply((T) config), prepared -> onLoad.accept((R) prepared)));
    }

    /**
     * Registers a hidden file that is not read into a type: what is stored is the parsed file, with
     * the keys it lacks filled in. For {@code messages.yml}, which is a tree of lines and not a record.
     */
    public @NotNull ConfigManager registerHiddenFile(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Consumer<CommentedConfigurationNode> onLoad,
            @NotNull String name
    ) {
        return add(false, new RegisteredConfig(name, folder, fileName, CommentedConfigurationNode.class, config -> config,
                config -> onLoad.accept((CommentedConfigurationNode) config)));
    }

    /**
     * Registers settings that are not one registered file, such as a folder read by listing it. They
     * are prepared with every file and stored in the same main-thread task, so a reload applies them
     * with the rest or not at all, and has finished only once they are in. {@code /hs admin config}
     * neither lists nor shows them.
     *
     * @param described what a failure names, as a file's path names a file
     * @param prepare   reads and builds the value, off the main thread; a throw fails the reload
     * @param store     stores the prepared value, on the main thread
     */
    @SuppressWarnings("unchecked")
    public <T> @NotNull ConfigManager registerPrepared(
            @NotNull String name,
            @NotNull String described,
            @NotNull Callable<T> prepare,
            @NotNull Consumer<T> store
    ) {
        String key = requireNewName(name);
        prepared.put(key, new Part(name, described, prepare::call, value -> store.accept((T) value)));
        return this;
    }

    /** The one place a registration is added, so the three kinds cannot disagree about a duplicate name. */
    private @NotNull ConfigManager add(boolean visible, @NotNull RegisteredConfig config) {
        (visible ? configs : hidden).put(requireNewName(config.name()), config);
        return this;
    }

    /** The key a registration is kept under, refusing a name already taken by any kind. */
    private @NotNull String requireNewName(@NotNull String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (configs.containsKey(key) || hidden.containsKey(key) || prepared.containsKey(key)) {
            throw new IllegalArgumentException("A config named '" + name + "' is already registered.");
        }
        return key;
    }

    /**
     * One part of a load: a registered file, or settings registered with {@link #registerPrepared}.
     *
     * @param name      the registration's name, for the log
     * @param described what a failure names: a file's path, or what the settings are read from
     * @param prepare   reads and builds the value; may throw, and runs before anything is stored
     * @param store     stores the prepared value; runs only once every part has been prepared
     */
    private record Part(@NotNull String name, @NotNull String described, @NotNull Callable<Object> prepare,
                        @NotNull Consumer<Object> store) {
    }

    private @NotNull Part partOf(@NotNull RegisteredConfig config) {
        return new Part(config.name(), config.resourcePath(), () -> config.prepare().apply(read(config)), config.store());
    }

    /** Thrown by {@link #reloadAll()} when a file could not be read; nothing was stored. */
    public static final class ConfigLoadException extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        private final String @NotNull [] failures;

        ConfigLoadException(@NotNull List<String> failures) {
            super("These config files could not be loaded, so no setting was changed: " + String.join("; ", failures));
            this.failures = failures.toArray(String[]::new);
        }

        /** One line per file that failed, naming the file and why. */
        public @NotNull List<String> failures() {
            return List.of(failures);
        }
    }

    /**
     * Loads (or reloads) every registered configuration, all or nothing. Every file is read and
     * prepared first, off the main thread. If any cannot be, each failure is logged, nothing is
     * stored, and the future fails with a {@link ConfigLoadException}: the settings in force before
     * the call stay in force. Only when every file read is each one stored, all of them in one task
     * on the main thread, so no main-thread reader sees one config new and another old. The future
     * completes once that task has run, back off the main thread, so the work chained on it does not
     * run there; it fails when the task could not be run, as on a server that is stopping.
     */
    public @NotNull CompletableFuture<Void> reloadAll() {
        StyledLog.debug(logger, "Config", "Starting config loading...");
        // One task for the whole registry: every file is small, and a task per file would put dozens
        // of blocking reads on the common pool that every other plugin's futures share.
        List<Part> parts = new ArrayList<>();
        configs.values().forEach(config -> parts.add(partOf(config)));
        hidden.values().forEach(config -> parts.add(partOf(config)));
        parts.addAll(prepared.values());
        return CompletableFuture.supplyAsync(() -> prepareAll(parts))
                .thenCompose(values -> storeOnMainThread(parts, values))
                .thenApplyAsync(Function.identity());
    }

    /** Reads and prepares every part, and throws {@link ConfigLoadException} naming each that failed. */
    private @NotNull List<Object> prepareAll(@NotNull List<Part> parts) {
        List<Object> values = new ArrayList<>(parts.size());
        List<String> failures = new ArrayList<>();
        for (Part part : parts) {
            try {
                values.add(part.prepare().call());
            } catch (Exception failure) {
                failures.add(part.described() + ": " + Failures.messageOf(failure));
                StyledLog.error(logger, "Config", "Failed to load " + part.name() + " config ("
                        + part.described() + ")", failure);
            }
        }
        if (!failures.isEmpty()) {
            throw new ConfigLoadException(failures);
        }
        return values;
    }

    /** Stores every prepared config in one main-thread task, and completes when it has run. */
    private @NotNull CompletableFuture<Void> storeOnMainThread(@NotNull List<Part> parts,
                                                               @NotNull List<Object> values) {
        CompletableFuture<Void> stored = new CompletableFuture<>();
        try {
            mainThread.execute(() -> {
                try {
                    for (int i = 0; i < parts.size(); i++) {
                        parts.get(i).store().accept(values.get(i));
                    }
                    StyledLog.info(logger, "Config", "All configurations loaded.");
                    stored.complete(null);
                } catch (Throwable failure) {
                    // Any failure at all ends the reload: the boot chain waits on it.
                    stored.completeExceptionally(failure);
                }
            });
        } catch (RuntimeException refused) {
            stored.completeExceptionally(refused);
        }
        return stored;
    }

    /**
     * Reads one registered file. Unlike {@link #readNow}, a file that is not valid YAML is a
     * failure here and not a fall back to the shipped settings: running a jail on defaults the
     * operator replaced is worse than refusing the reload.
     */
    private @NotNull Object read(@NotNull RegisteredConfig config) throws IOException {
        BundledYaml.Loaded loaded = files.load(config.resourcePath(), config.type());
        report(logger, loaded);
        if (loaded.unreadable().isPresent()) {
            throw new IOException(loaded.unreadable().orElseThrow());
        }
        if (config.type() == CommentedConfigurationNode.class) {
            return loaded.node();
        }
        return mapped(loaded, config.type(), refusal -> StyledLog.warn(logger, "Config", refusal));
    }

    /** A loaded file read into its type, with each sound and particle it names checked. */
    private static <T> @NotNull T mapped(@NotNull BundledYaml.Loaded loaded, @NotNull Class<T> type, @NotNull Consumer<String> refusals)
            throws IOException {
        T value = ConfigMapping.read(loaded, type, refusals);
        if (value instanceof SoundSettings sounds) {
            SoundKeys.refuseInvalid(loaded.resourcePath(), sounds, refusals);
        }
        if (value instanceof ParticleNames.Settings particles) {
            ParticleNames.refuseInvalid(loaded.resourcePath(), particles, refusals);
        }
        return value;
    }

    /**
     * Reads one shipped file straight away and throws when it cannot: seeds the operator's copy,
     * fills the keys it lacks, reports what that did, and refuses a bad value one key at a time.
     * For the files read outside the list of registered files: the shipped driven clues. A file that cannot be read
     * reads as the shipped one here.
     */
    public static <T> @NotNull T readNow(
            @NotNull BundledYaml files,
            @NotNull Logger logger,
            @NotNull String resourcePath,
            @NotNull Class<T> type
    ) throws IOException {
        return readFile(files, resourcePath, type, loaded -> report(logger, loaded),
                refusal -> StyledLog.warn(logger, "Config", refusal)).value();
    }

    /**
     * Reads an operator's file the jar does not ship, as a driven clue an operator adds, and throws
     * when it cannot be used: when it is unreadable, or lacks a key, since nothing ships to fill it
     * from. The message names the key and what to write.
     */
    public static <T> @NotNull T readOwn(
            @NotNull BundledYaml files,
            @NotNull Logger logger,
            @NotNull String resourcePath,
            @NotNull Class<T> type
    ) throws IOException {
        BundledYaml.Loaded loaded = files.loadOwn(resourcePath, type);
        if (loaded.unreadable().isPresent()) {
            throw new IOException(loaded.unreadable().orElseThrow());
        }
        return mapped(loaded, type, refusal -> StyledLog.warn(logger, "Config", refusal));
    }

    /**
     * What an early read of a file found.
     *
     * @param value      the file read into its type; the shipped values when the file is unreadable
     * @param unreadable what is wrong with the file and what to do, when it could not be read, else empty
     */
    public record Peeked<T>(@NotNull T value, @NotNull Optional<String> unreadable) {
    }

    /**
     * Reads one shipped file like {@link #readNow} but says nothing about it, for a read followed
     * by the registry's own load of the same file, which reports it once. A file that cannot be read
     * is not a failure here: it answers the shipped values with {@link Peeked#unreadable()} set, which
     * is what the boot relies on to stop at once with {@link #unreadableLine}. A file the operator
     * lacks is copied out of the jar and read, as on a fresh install.
     */
    public static <T> @NotNull Peeked<T> peekNow(
            @NotNull BundledYaml files,
            @NotNull String resourcePath,
            @NotNull Class<T> type
    ) throws IOException {
        return readFile(files, resourcePath, type, loaded -> { }, refusal -> { });
    }

    private static <T> @NotNull Peeked<T> readFile(
            @NotNull BundledYaml files,
            @NotNull String resourcePath,
            @NotNull Class<T> type,
            @NotNull Consumer<BundledYaml.Loaded> reporter,
            @NotNull Consumer<String> refusals
    ) throws IOException {
        BundledYaml.Loaded loaded = files.load(resourcePath, type);
        reporter.accept(loaded);
        return new Peeked<>(mapped(loaded, type, refusals), loaded.unreadable());
    }

    /** The console line for a file that could not be read: the file, why, and where the shipped copy is. */
    public static @NotNull String unreadableLine(@NotNull String resourcePath, @NotNull String reason) {
        return resourcePath + " could not be read. " + reason
                + " The shipped file is at " + BundledYaml.REFERENCE_DIRECTORY + "/" + resourcePath + ".";
    }

    /** Tells the operator what loading did to their file, when it did anything worth knowing. */
    public static void report(@NotNull Logger logger, @NotNull BundledYaml.Loaded loaded) {
        String path = loaded.resourcePath();
        if (loaded.unreadable().isPresent()) {
            StyledLog.error(logger, "Config", unreadableLine(path, loaded.unreadable().orElseThrow()));
            return;
        }
        if (loaded.seeded()) {
            StyledLog.debug(logger, "Config", path + " created from the shipped defaults.");
        }
        if (!loaded.missing().isEmpty()) {
            boolean one = loaded.missing().size() == 1;
            StyledLog.warn(logger, "Config", path + " is missing " + (one ? "a key" : loaded.missing().size() + " keys")
                    + " added in this version: " + String.join(", ", loaded.missing()) + ". "
                    + (one ? "Its shipped value is in use. Copy it from " : "Their shipped values are in use. Copy them from ")
                    + BundledYaml.REFERENCE_DIRECTORY + "/" + path + " to change " + (one ? "it." : "them."));
        }
    }

    /** The files every config is loaded from, for the admin inspector. */
    public @NotNull BundledYaml files() {
        return files;
    }

    /** Gets the names of every registered config, sorted alphabetically. Tab-completion source. */
    public @NotNull List<String> configNames() {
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
