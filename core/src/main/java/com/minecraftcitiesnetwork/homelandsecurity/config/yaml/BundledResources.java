package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * The config files shipped inside the plugin jar.
 * <p>
 * An interface rather than calls to {@code JavaPlugin.getResource} so the seeding and merging it
 * feeds can be exercised in a test against {@code src/main/resources} with no server running.
 */
public interface BundledResources {

    /** The shipped file at this path, or empty when nothing is shipped there. */
    @NotNull Optional<InputStream> open(@NotNull String path) throws IOException;

    /** The names of the {@code .yml} files shipped directly inside this directory, sorted. */
    @NotNull List<String> list(@NotNull String directory) throws IOException;

    /** Resources from the plugin's own jar, opened through the plugin so the classloader is right. */
    static @NotNull BundledResources jar(@NotNull File jar, @NotNull Function<String, Optional<InputStream>> opener) {
        return new BundledResources() {
            @Override
            public @NotNull Optional<InputStream> open(@NotNull String path) {
                return opener.apply(path);
            }

            @Override
            public @NotNull List<String> list(@NotNull String directory) throws IOException {
                String prefix = directory.endsWith("/") ? directory : directory + "/";
                List<String> names = new ArrayList<>();
                try (JarFile file = new JarFile(jar)) {
                    Enumeration<JarEntry> entries = file.entries();
                    while (entries.hasMoreElements()) {
                        JarEntry entry = entries.nextElement();
                        String name = entry.getName();
                        if (entry.isDirectory() || !name.startsWith(prefix) || !name.endsWith(".yml")) {
                            continue;
                        }
                        String rest = name.substring(prefix.length());
                        if (!rest.contains("/")) {
                            names.add(rest);
                        }
                    }
                }
                names.sort(null);
                return names;
            }
        };
    }

    /** Resources from a directory laid out like the jar - {@code src/main/resources} in a test. */
    static @NotNull BundledResources directory(@NotNull Path root) {
        return new BundledResources() {
            @Override
            public @NotNull Optional<InputStream> open(@NotNull String path) throws IOException {
                Path file = root.resolve(path);
                return Files.isRegularFile(file) ? Optional.of(Files.newInputStream(file)) : Optional.empty();
            }

            @Override
            public @NotNull List<String> list(@NotNull String directory) throws IOException {
                Path folder = root.resolve(directory);
                if (!Files.isDirectory(folder)) {
                    return List.of();
                }
                try (Stream<Path> files = Files.list(folder)) {
                    return files.filter(Files::isRegularFile)
                            .map(path -> path.getFileName().toString())
                            .filter(name -> name.endsWith(".yml"))
                            .sorted()
                            .toList();
                }
            }
        };
    }
}
