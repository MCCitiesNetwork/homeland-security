package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
 * Different: only keys that are absent are filled - see {@link MissingKeys} - and only in memory. The
 * operator's file is never written once it exists, so its comments and layout stay as they left them.
 * A key written with nothing after it is not absent - see {@link YamlText} - since blank is how a
 * template is switched off: it reads as the empty value of the type it is read as. A section written
 * with nothing under it is absent, and filled. The load reports which keys the file lacks, and the
 * reference copy is where an operator takes them from.
 * <p>
 * The jar cannot change under a running server, so each shipped file is read and parsed once and
 * reused by every later load and reload.
 */
public final class BundledYaml {

    /** Where the reference copies of the shipped files are written, under the data folder. */
    public static final @NotNull String REFERENCE_DIRECTORY = "defaults";

    /** Records which shipped files a scanned directory has been given, so a deleted one stays deleted. */
    static final @NotNull String SHIPPED_MARKER = ".shipped-files";

    /**
     * One loaded file.
     *
     * @param node       what the plugin reads: the operator's file with any absent keys filled from the
     *                   shipped one and each blank key given its empty value, or a copy of the shipped
     *                   file when the operator's cannot be read
     * @param shipped    the shipped file, for falling back one key at a time
     * @param missing    keys the operator's file lacks, filled here from the shipped file. The
     *                   operator's file is never written: they copy a key from the reference copy
     * @param bare       keys written with nothing after them whose type has no empty value - a number,
     *                   a switch, an enum or a section - left absent for the mapping to answer for
     * @param seeded     whether the file was created from the shipped one on this load
     * @param unreadable what is wrong and what to do when the operator's file is not UTF-8 text or not valid
     *                   YAML, else empty
     */
    public record Loaded(
            @NotNull String resourcePath,
            @NotNull CommentedConfigurationNode node,
            @NotNull CommentedConfigurationNode shipped,
            @NotNull List<String> missing,
            @NotNull List<List<String>> bare,
            boolean seeded,
            @NotNull Optional<String> unreadable
    ) {
    }

    private final @NotNull Path dataFolder;
    private final @NotNull BundledResources resources;
    private final @NotNull Map<String, String> shippedTexts = new ConcurrentHashMap<>();
    private final @NotNull Map<String, CommentedConfigurationNode> shippedNodes = new ConcurrentHashMap<>();

    public BundledYaml(@NotNull Path dataFolder, @NotNull BundledResources resources) {
        this.dataFolder = dataFolder;
        this.resources = resources;
    }

    /** Where the operator's copy of a shipped file lives. */
    public @NotNull Path liveFile(@NotNull String resourcePath) {
        return dataFolder.resolve(resourcePath);
    }

    /** The shipped text of a file, or empty when the jar has no such file. */
    public @NotNull Optional<String> shippedText(@NotNull String resourcePath) throws IOException {
        String cached = shippedTexts.get(resourcePath);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<InputStream> opened = resources.open(resourcePath);
        if (opened.isEmpty()) {
            return Optional.empty();
        }
        try (InputStream in = opened.orElseThrow()) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            shippedTexts.put(resourcePath, text);
            return Optional.of(text);
        }
    }

    /** The shipped files directly inside a directory. */
    public @NotNull List<String> shippedFiles(@NotNull String directory) throws IOException {
        return resources.list(directory);
    }

    /**
     * Seeds, merges and reads one shipped file that is a tree of text lines and not a record, as
     * {@code messages.yml} is: a key written with nothing after it reads as an empty line.
     *
     * @throws IllegalStateException when the jar does not ship this file, or ships it broken - a
     *                               packaging mistake the shipped-config tests exist to catch
     */
    public @NotNull Loaded load(@NotNull String resourcePath) throws IOException {
        return load(resourcePath, CommentedConfigurationNode.class);
    }

    /**
     * Seeds, merges and reads one shipped file that is read into {@code type}. A key the operator's
     * file lacks is filled from the shipped one, and a key written with nothing after it reads as the
     * empty value of the type it is read as: see {@link #blankBareKeys}.
     *
     * @throws IllegalStateException when the jar does not ship this file, or ships it broken - a
     *                               packaging mistake the shipped-config tests exist to catch
     */
    public @NotNull Loaded load(@NotNull String resourcePath, @NotNull Class<?> type) throws IOException {
        String shippedText = shippedText(resourcePath)
                .orElseThrow(() -> new IllegalStateException(resourcePath + " is not shipped in the plugin jar"));
        CommentedConfigurationNode shipped = shippedNode(resourcePath, shippedText);

        Path file = liveFile(resourcePath);
        boolean seeded = seedIfAbsent(file, shippedText);
        writeReferenceCopy(resourcePath, shippedText);

        Read read = read(file);
        if (read.unreadable().isPresent()) {
            return new Loaded(resourcePath, shipped.copy(), shipped, List.of(), List.of(), seeded, read.unreadable());
        }
        CommentedConfigurationNode live = read.node();
        String liveText = read.text();

        List<String> missing = new ArrayList<>();
        for (List<String> path : MissingKeys.find(live, shipped)) {
            CommentedConfigurationNode shippedValue = shipped.node(path.toArray());
            if (!YamlText.contains(liveText, path)) {
                live.node(path.toArray()).from(shippedValue);
                missing.add(String.join(".", path));
            } else if (shippedValue.isMap()) {
                // A section written with nothing under it switches nothing off: it has the shipped keys.
                live.node(path.toArray()).from(shippedValue);
                missing.addAll(sectionKeys(path, shippedValue));
            }
        }
        List<List<String>> bare = blankBareKeys(live, liveText, type);
        return new Loaded(resourcePath, live, shipped, List.copyOf(missing), bare, seeded, Optional.empty());
    }

    /**
     * Reads an operator's file the jar does not ship, as a driven clue an operator adds, into
     * {@code type}. Nothing ships to fill it from, so a key it lacks reads as a blank one does: the
     * empty value of its type. A number or a switch it lacks reads as zero or false, as it always has.
     */
    public @NotNull Loaded loadOwn(@NotNull String resourcePath, @NotNull Class<?> type) throws IOException {
        CommentedConfigurationNode nothingShipped = CommentedConfigurationNode.root();
        Read read = read(liveFile(resourcePath));
        if (read.unreadable().isPresent()) {
            return new Loaded(resourcePath, nothingShipped.copy(), nothingShipped, List.of(), List.of(), false,
                    read.unreadable());
        }
        List<List<String>> bare = blankBareKeys(read.node(), read.text(), type);
        for (List<String> path : ConfigKeys.keyPaths(type)) {
            CommentedConfigurationNode value = read.node().node(path.toArray());
            if (value.virtual()) {
                ConfigKeys.emptyValueOf(type, path).ifPresent(value::raw);
            }
        }
        return new Loaded(resourcePath, read.node(), nothingShipped, List.of(), bare, false, Optional.empty());
    }

    /** An operator's file as text and parsed, or what is wrong with it. */
    private record Read(@NotNull String text, @NotNull CommentedConfigurationNode node, @NotNull Optional<String> unreadable) {
    }

    private static @NotNull Read read(@NotNull Path file) throws IOException {
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (CharacterCodingException notUtf8) {
            return new Read("", CommentedConfigurationNode.root(), Optional.of("The file is not UTF-8 text. Save it as UTF-8."));
        }
        try {
            return new Read(text, ConfigYaml.parse(text), Optional.empty());
        } catch (ConfigurateException unreadable) {
            return new Read(text, CommentedConfigurationNode.root(),
                    Optional.of("The file is not valid YAML: " + Objects.requireNonNullElse(unreadable.getMessage(), "no detail")));
        }
    }

    /** The keys of a shipped section, by their full path, as the load reports them. */
    private static @NotNull List<String> sectionKeys(@NotNull List<String> path, @NotNull CommentedConfigurationNode section) {
        List<String> keys = new ArrayList<>();
        for (Object key : section.childrenMap().keySet()) {
            keys.add(String.join(".", path) + "." + key);
        }
        return keys;
    }

    /** Copies the shipped file to {@code file} when the operator has none, and says whether it did. */
    private static boolean seedIfAbsent(@NotNull Path file, @NotNull String shippedText) throws IOException {
        if (Files.exists(file)) {
            return false;
        }
        Files.createDirectories(file.getParent());
        Files.writeString(file, shippedText, StandardCharsets.UTF_8);
        return true;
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
                Optional<String> text = shippedText(resourcePath);
                if (text.isPresent()) {
                    Files.writeString(file, text.orElseThrow(), StandardCharsets.UTF_8);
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

    /**
     * Gives each key the operator wrote with nothing after it the empty value of the type it is read
     * as: an empty string, an empty list or an empty map. It parses as absent, yet it is in the file:
     * the operator blanked it, and blank is how a sound or a message is switched off. Left absent, a
     * required key would fail the load or fall back to the shipped value - the opposite of what they
     * wrote. The type decides, not the shipped file, so a key in an entry the operator added, which
     * nothing ships, is blanked the same. A number, a switch, an enum or a section has no empty value:
     * it is returned, still absent, for the mapping to answer for; a section with a shipped
     * counterpart has already been filled from it.
     */
    private static @NotNull List<List<String>> blankBareKeys(@NotNull CommentedConfigurationNode live, @NotNull String text,
                                                             @NotNull Class<?> type) {
        List<List<String>> bare = new ArrayList<>();
        for (List<String> path : YamlText.keyPaths(text)) {
            if (writtenAsNothing(live, path)) {
                Optional<Object> empty = emptyValueOf(type, path);
                if (empty.isPresent()) {
                    live.node(path.toArray()).raw(empty.orElseThrow());
                } else if (ConfigKeys.typeAt(type, path).isPresent()) {
                    bare.add(path);
                }
            }
        }
        return List.copyOf(bare);
    }

    /** Whether the key parsed as absent, inside sections and not inside a list or a value. */
    private static boolean writtenAsNothing(@NotNull CommentedConfigurationNode live, @NotNull List<String> path) {
        for (int depth = 1; depth < path.size(); depth++) {
            CommentedConfigurationNode ancestor = live.node(path.subList(0, depth).toArray());
            if (!ancestor.virtual() && !ancestor.isMap()) {
                return false;
            }
        }
        return live.node(path.toArray()).virtual();
    }

    /** The empty value of the type the key at this path is read as; a tree of lines reads it as an empty line. */
    private static @NotNull Optional<Object> emptyValueOf(@NotNull Class<?> type, @NotNull List<String> path) {
        if (ConfigurationNode.class.isAssignableFrom(type)) {
            return Optional.of("");
        }
        return ConfigKeys.emptyValueOf(type, path);
    }
}
