package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.HomelandSecurityApi;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.jetbrains.annotations.NotNull;

/**
 * Where each module's sources and classes are, for the tests that read them.
 * <p>
 * The tests run in the plugin module, but the plugin's code is in three: api, core and the plugin
 * itself. A test that read only its own module's folder would pass while it stopped looking at the
 * other two, so every such test reads them through here.
 */
public final class Modules {

    /** The modules with main code, by folder from the repository's root, in the order they depend. */
    private static final List<String> FOLDERS = List.of("api", "core", "platform/paper-plugin");

    private Modules() {
    }

    /** The repository's root: the nearest folder at or above the working directory with the settings script. */
    public static @NotNull Path root() {
        Path folder = Path.of("").toAbsolutePath();
        while (!Files.isRegularFile(folder.resolve("settings.gradle.kts"))) {
            folder = Optional.ofNullable(folder.getParent())
                    .orElseThrow(() -> new IllegalStateException("No settings.gradle.kts at or above " + Path.of("").toAbsolutePath()));
        }
        return folder;
    }

    /** The plugin module's folder. */
    public static @NotNull Path plugin() {
        return root().resolve("platform/paper-plugin");
    }

    /**
     * The plugin class's name as the bytecode writes it, such as {@code com/example/paper/HomelandSecurity}.
     * Read off the class, as {@code paper-plugin.yml}'s {@code main} is held to it, so moving the class
     * changes no test.
     */
    public static @NotNull String pluginClassInternalName() {
        return HomelandSecurity.class.getName().replace('.', '/');
    }

    /** The plugin class's source file. */
    public static @NotNull Path pluginSource() {
        return plugin().resolve("src/main/java").resolve(pluginClassInternalName() + ".java");
    }

    /** Every module's {@code src/main/java}. */
    public static @NotNull List<Path> mainJava() {
        Path root = root();
        return FOLDERS.stream().map(folder -> root.resolve(folder).resolve("src/main/java")).toList();
    }

    /** Every module's {@code src/main/resources} that exists. */
    public static @NotNull List<Path> mainResources() {
        Path root = root();
        return FOLDERS.stream().map(folder -> root.resolve(folder).resolve("src/main/resources")).filter(Files::isDirectory).toList();
    }

    /** The main resource at {@code relative}, from whichever one module holds it. */
    public static @NotNull Path mainResource(@NotNull String relative) {
        List<Path> found = mainResources().stream().map(folder -> folder.resolve(relative)).filter(Files::exists).toList();
        if (found.size() != 1) {
            throw new IllegalStateException(relative + " is in " + found.size() + " modules' resources, not one: " + found);
        }
        return found.getFirst();
    }

    /** The folder or jar each module's main classes are read from, as the tests' classpath holds them. */
    public static @NotNull List<Path> mainClasses() {
        List<Path> outputs = List.of(outputOf(HomelandSecurityApi.class), outputOf(HomelandDatabase.class), outputOf(HomelandSecurity.class));
        if (outputs.stream().distinct().count() != outputs.size()) {
            throw new IllegalStateException("api, core and the plugin should each have their own classes, but they share: " + outputs);
        }
        return outputs;
    }

    private static @NotNull Path outputOf(@NotNull Class<?> type) {
        try {
            return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException("The classes of " + type.getName() + " have no path", e);
        }
    }
}
