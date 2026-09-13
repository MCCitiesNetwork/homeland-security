package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gets an operator's config file into a state the plugin can read, starting from what ships in the
 * jar - the way Realty's {@code copyDefaultsYaml} does, with two differences this plugin needs.
 * <p>
 * The same as Realty: a file the server does not have yet is copied from the jar byte for byte,
 * comments and all; every key the shipped file has and the operator's lacks is filled from the
 * shipped value; and a read-only reference copy of the shipped file is written under
 * {@value #REFERENCE_DIRECTORY}/ on every load, so an operator can always see what a current,
 * complete file looks like and diff theirs against it.
 * <p>
 * Different: only keys that are absent are filled - see {@link MissingKeys} - and they are added to
 * the file as text, with their comments, rather than by saving the whole file back through
 * Configurate, which would strip every comment in it - see {@link YamlKeyInserter}. A file that is
 * missing nothing is never written. The patch is re-read before it is written, and if it would not
 * read back complete it is not written at all: the new keys still take effect from the shipped
 * values, and the load reports which ones the file is missing.
 * <p>
 * The jar cannot change under a running server, so each shipped file is read and parsed once and
 * reused by every later load and reload.
 */
public final class BundledYaml {

    /** Where the reference copies of the shipped files are written, under the data folder. */
    public static final String REFERENCE_DIRECTORY = "defaults";

    /** Records which shipped files a scanned directory has been given, so a deleted one stays deleted. */
    static final String SHIPPED_MARKER = ".shipped-files";

    /**
     * One loaded file.
     *
     * @param node       what the plugin reads: the operator's file with any absent keys filled from the
     *                   shipped one, or a copy of the shipped file when the operator's cannot be read
     * @param shipped    the shipped file, for falling back one key at a time
     * @param added      keys filled from the shipped file and written into the operator's file
     * @param unwritten  keys filled from the shipped file that could not be written into it
     * @param seeded     whether the file was created from the shipped one on this load
     * @param unreadable the parser's complaint when the operator's file is not valid YAML, else null
     */
    public record Loaded(
            @NotNull String resourcePath,
            @NotNull CommentedConfigurationNode node,
            @NotNull CommentedConfigurationNode shipped,
            @NotNull List<String> added,
            @NotNull List<String> unwritten,
            boolean seeded,
            @Nullable String unreadable
    ) {
    }

    private final Path dataFolder;
    private final BundledResources resources;
    private final Map<String, String> shippedTexts = new ConcurrentHashMap<>();
    private final Map<String, CommentedConfigurationNode> shippedNodes = new ConcurrentHashMap<>();

    public BundledYaml(@NotNull Path dataFolder, @NotNull BundledResources resources) {
        this.dataFolder = dataFolder;
        this.resources = resources;
    }

    /** Where the operator's copy of a shipped file lives. */
    public @NotNull Path liveFile(@NotNull String resourcePath) {
        return dataFolder.resolve(resourcePath);
    }

    /** The shipped text of a file, or null when the jar has no such file. */
    public @Nullable String shippedText(@NotNull String resourcePath) throws IOException {
        String cached = shippedTexts.get(resourcePath);
        if (cached != null) {
            return cached;
        }
        try (InputStream in = resources.open(resourcePath)) {
            if (in == null) {
                return null;
            }
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            shippedTexts.put(resourcePath, text);
            return text;
        }
    }

    /** The shipped files directly inside a directory. */
    public @NotNull List<String> shippedFiles(@NotNull String directory) throws IOException {
        return resources.list(directory);
    }

    /**
     * Seeds, merges and reads one shipped file.
     *
     * @throws IllegalStateException when the jar does not ship this file, or ships it broken - a
     *                               packaging mistake the shipped-config tests exist to catch
     */
    public @NotNull Loaded load(@NotNull String resourcePath) throws IOException {
        String shippedText = shippedText(resourcePath);
        if (shippedText == null) {
            throw new IllegalStateException(resourcePath + " is not shipped in the plugin jar");
        }
        CommentedConfigurationNode shipped = shippedNode(resourcePath, shippedText);

        Path file = liveFile(resourcePath);
        boolean seeded = false;
        if (!Files.exists(file)) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, shippedText, StandardCharsets.UTF_8);
            seeded = true;
        }
        writeReferenceCopy(resourcePath, shippedText);

        String liveText = Files.readString(file, StandardCharsets.UTF_8);
        CommentedConfigurationNode live;
        try {
            live = ConfigYaml.parse(liveText);
        } catch (ConfigurateException unreadable) {
            return new Loaded(resourcePath, shipped.copy(), shipped, List.of(), List.of(), seeded, unreadable.getMessage());
        }

        List<List<String>> missing = new ArrayList<>();
        for (List<String> path : MissingKeys.find(live, shipped)) {
            // A key written with nothing after it reads as absent, but it is in the file: adding it
            // again would put a second copy of the key under the first.
            if (!YamlKeyInserter.contains(liveText, path)) {
                missing.add(path);
            }
        }
        if (missing.isEmpty()) {
            return new Loaded(resourcePath, live, shipped, List.of(), List.of(), seeded, null);
        }

        List<String> names = new ArrayList<>();
        for (List<String> path : missing) {
            live.node(path.toArray()).from(shipped.node(path.toArray()));
            names.add(String.join(".", path));
        }

        String patched;
        try {
            patched = YamlKeyInserter.insert(liveText, shippedText, missing);
        } catch (IllegalArgumentException cannotPlace) {
            return new Loaded(resourcePath, live, shipped, List.of(), names, seeded, null);
        }
        if (!readsBackComplete(patched, missing)) {
            return new Loaded(resourcePath, live, shipped, List.of(), names, seeded, null);
        }
        writeAtomically(file, patched);
        return new Loaded(resourcePath, live, shipped, names, List.of(), seeded, null);
    }

    /** The parsed shipped file, as a copy: every load is handed a tree nobody else holds. */
    private @NotNull CommentedConfigurationNode shippedNode(@NotNull String resourcePath, @NotNull String shippedText) {
        CommentedConfigurationNode parsed = shippedNodes.get(resourcePath);
        if (parsed == null) {
            try {
                parsed = ConfigYaml.parse(shippedText);
            } catch (ConfigurateException broken) {
                throw new IllegalStateException("the shipped " + resourcePath + " does not parse: " + broken.getMessage(), broken);
            }
            shippedNodes.put(resourcePath, parsed);
        }
        return parsed.copy();
    }

    /**
     * Gives a scanned directory - one whose files are read by listing it, like the driven clues - the
     * shipped files it has not had yet.
     * <p>
     * A shipped file is copied in once. The directory remembers which ones it has been given, so a
     * file an operator deletes stays deleted, while a file added in a later release still arrives.
     * A directory from before this was recorded counts every shipped file already in it as given.
     *
     * @return the names of the files copied in on this call
     */
    public @NotNull List<String> seedDirectory(@NotNull String directory) throws IOException {
        Path folder = dataFolder.resolve(directory);
        Files.createDirectories(folder);
        Path marker = folder.resolve(SHIPPED_MARKER);

        Set<String> given = new LinkedHashSet<>();
        if (Files.exists(marker)) {
            for (String line : Files.readAllLines(marker, StandardCharsets.UTF_8)) {
                if (!line.isBlank() && !line.startsWith("#")) {
                    given.add(line.strip());
                }
            }
        }

        List<String> copied = new ArrayList<>();
        for (String name : resources.list(directory)) {
            String resourcePath = directory + "/" + name;
            Path file = folder.resolve(name);
            if (!given.contains(name) && !Files.exists(file)) {
                String text = shippedText(resourcePath);
                if (text != null) {
                    Files.writeString(file, text, StandardCharsets.UTF_8);
                    copied.add(name);
                }
            }
            given.add(name);
        }

        List<String> lines = new ArrayList<>();
        lines.add("# Shipped files this folder has been given. Delete one of them and it stays deleted;");
        lines.add("# remove its name from this list to have it copied in again at the next load.");
        lines.addAll(given);
        String text = String.join("\n", lines) + "\n";
        if (!Files.exists(marker) || !Files.readString(marker, StandardCharsets.UTF_8).equals(text)) {
            Files.writeString(marker, text, StandardCharsets.UTF_8);
        }
        return copied;
    }

    private void writeReferenceCopy(@NotNull String resourcePath, @NotNull String shippedText) throws IOException {
        Path reference = dataFolder.resolve(REFERENCE_DIRECTORY).resolve(resourcePath);
        if (Files.exists(reference) && Files.readString(reference, StandardCharsets.UTF_8).equals(shippedText)) {
            return;
        }
        Files.createDirectories(reference.getParent());
        Files.writeString(reference, shippedText, StandardCharsets.UTF_8);
    }

    private static boolean readsBackComplete(@NotNull String text, @NotNull List<List<String>> paths) {
        try {
            CommentedConfigurationNode reread = ConfigYaml.parse(text);
            for (List<String> path : paths) {
                if (reread.node(path.toArray()).virtual()) {
                    return false;
                }
            }
            return true;
        } catch (ConfigurateException broken) {
            return false;
        }
    }

    private static void writeAtomically(@NotNull Path file, @NotNull String text) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
