package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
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
 * Configs are registered once (folder, file, generated class, and the callback that stores the
 * loaded value); {@link #reloadAll()} then drives a fresh {@link ConfigLoader} pass over the whole
 * registry, so loading and reloading always cover the same set. The registry is also what powers
 * {@code /hs admin config}: it knows every config by name and, through the annotated source class,
 * which YAML keys each file is expected to contain.
 */
public class ConfigManager {

    private static final String GENERATED_PREFIX = "Generated";

    private final HomelandSecurity plugin;
    private final Map<String, RegisteredConfig> configs = new LinkedHashMap<>();

    public ConfigManager(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    /**
     * One registered configuration file.
     *
     * @param name           unique human-readable name, used for logs and the admin command
     * @param folder         the folder the file lives in
     * @param fileName       the YAML file name
     * @param generatedClass the annotation-processor generated config class
     * @param onLoad         callback that stores the loaded generated instance
     * @param annotatedClass the hand-written {@code @Configurable} class the generated one was
     *                       emitted from, or null when it could not be resolved; source of the
     *                       {@code @ConfigValue} field metadata used by inspection
     */
    public record RegisteredConfig(
            @NotNull String name,
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<?> generatedClass,
            @NotNull Consumer<Object> onLoad,
            @Nullable Class<?> annotatedClass
    ) {}

    /**
     * Registers a configuration whose consumers take the generated type directly.
     */
    @SuppressWarnings("unchecked")
    public <G> @NotNull ConfigManager register(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<G> generatedClass,
            @NotNull Consumer<G> onLoad,
            @NotNull String name
    ) {
        if (configs.containsKey(name.toLowerCase())) {
            throw new IllegalArgumentException("A config named '" + name + "' is already registered.");
        }
        configs.put(name.toLowerCase(), new RegisteredConfig(
                name, folder, fileName, generatedClass,
                config -> onLoad.accept((G) config),
                resolveAnnotatedClass(generatedClass)
        ));
        return this;
    }

    /**
     * Registers a configuration wrapped by a hand-written adapter.
     */
    public <G, T> @NotNull ConfigManager registerTransform(
            @NotNull ConfigFolder folder,
            @NotNull String fileName,
            @NotNull Class<G> generatedClass,
            @NotNull Function<G, T> transformer,
            @NotNull Consumer<T> onLoad,
            @NotNull String name
    ) {
        return register(folder, fileName, generatedClass,
                config -> onLoad.accept(transformer.apply(config)), name);
    }

    /**
     * Loads (or reloads) every registered configuration through a fresh {@link ConfigLoader} pass.
     */
    @SuppressWarnings("unchecked")
    public @NotNull CompletableFuture<Void> reloadAll() {
        ConfigLoader loader = new ConfigLoader(plugin);
        for (RegisteredConfig entry : configs.values()) {
            loader.load(entry.folder(), entry.fileName(), (Class<Object>) entry.generatedClass(),
                    entry.onLoad(), entry.name());
        }
        return loader.loadAll();
    }

    /**
     * Gets the names of every registered config, sorted alphabetically. Tab-completion source.
     */
    public @NotNull List<String> getConfigNames() {
        List<String> names = new ArrayList<>(configs.size());
        for (RegisteredConfig entry : configs.values()) {
            names.add(entry.name());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /**
     * Looks a registered config up by name, case-insensitively.
     */
    public @NotNull Optional<RegisteredConfig> getConfig(@NotNull String name) {
        return Optional.ofNullable(configs.get(name.toLowerCase()));
    }

    /**
     * Resolves the handwritten {@code @Configurable} class a generated config was emitted from.
     * <p>
     * The processor emits {@code GeneratedX} into the package of the annotated class {@code X},
     * and every config in this plugin names its generated class with the {@code Generated} prefix,
     * so the source class is looked up by stripping the prefix in the same package. The candidate
     * only counts when it actually carries {@code @ConfigValue} fields; otherwise inspection falls
     * back to a raw key dump.
     */
    private static @Nullable Class<?> resolveAnnotatedClass(@NotNull Class<?> generatedClass) {
        String simpleName = generatedClass.getSimpleName();
        if (!simpleName.startsWith(GENERATED_PREFIX)) {
            return null;
        }

        String candidateName = generatedClass.getPackageName() + "." + simpleName.substring(GENERATED_PREFIX.length());
        try {
            Class<?> candidate = Class.forName(candidateName);
            return hasConfigValueFields(candidate) ? candidate : null;
        } catch (ClassNotFoundException notFound) {
            return null;
        }
    }

    private static boolean hasConfigValueFields(@NotNull Class<?> annotatedClass) {
        for (Class<?> cls = annotatedClass; cls != null && cls != Object.class; cls = cls.getSuperclass()) {
            for (Field field : cls.getDeclaredFields()) {
                if (field.getAnnotation(ConfigValue.class) != null) {
                    return true;
                }
            }
            // The processor also honors @ConfigValue on interface methods (tool/minigame configs).
            for (Class<?> iface : cls.getInterfaces()) {
                for (Method method : iface.getMethods()) {
                    if (method.getAnnotation(ConfigValue.class) != null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Whether this field documents blank as one of its settings rather than as an oversight.
     * <p>
     * Read off the field's own comment, because that is where the decision is already written: an
     * optional template says "Leave empty to disable" in the text an operator reads in the file.
     * Warning about those every boot trains an admin to scroll past the line that also carries the
     * templates nobody has filled in yet, which is the one the warning exists for.
     */
    private static boolean blankIsSupported(@NotNull ConfigInspector.FieldReport field) {
        String comment = field.comment().toLowerCase(Locale.ROOT);

        return comment.contains("leave empty") || comment.contains("leave blank");
    }

    /**
     * Inspects every registered config and warns about template gaps: keys that are missing from
     * the file (they load silently as null/0/false) and string keys that are present but blank
     * (blank MiniMessage templates silently disable their surface). One warning line per affected
     * config, so an admin can see at boot which screens and notifications are still unconfigured.
     * <p>
     * A template the field itself documents as switchable off is not a gap - see
     * {@link #blankIsSupported(ConfigInspector.FieldReport)}.
     */
    public void reportTemplateGaps(@NotNull HomelandSecurity plugin) {
        ConfigInspector inspector = new ConfigInspector(plugin);
        for (RegisteredConfig config : configs.values()) {
            inspector.inspectAsync(config)
                    .thenAccept(inspection -> {
                        if (inspection.syntaxError() != null) {
                            return; // the load already logged the failure loudly
                        }

                        List<String> missing = new ArrayList<>();
                        List<String> blank = new ArrayList<>();
                        for (ConfigInspector.FieldReport field : inspection.fields()) {
                            if (!field.present()) {
                                missing.add(field.key());
                            } else if (field.value() instanceof String string && string.isBlank()
                                    && !blankIsSupported(field)) {
                                blank.add(field.key());
                            }
                        }

                        if (missing.isEmpty() && blank.isEmpty()) {
                            return;
                        }

                        StringBuilder message = new StringBuilder(config.name()).append(":");
                        if (!blank.isEmpty()) {
                            message.append(" blank templates [").append(String.join(", ", blank)).append("]");
                        }
                        if (!missing.isEmpty()) {
                            message.append(" missing keys [").append(String.join(", ", missing)).append("]");
                        }
                        StyledLog.warn(plugin.getComponentLogger(), "Config", message.toString());
                    })
                    .exceptionally(ex -> {
                        StyledLog.warn(plugin.getComponentLogger(), "Config",
                                "Could not inspect " + config.name() + " for template gaps: " + ex.getMessage());
                        return null;
                    });
        }
    }
}
