package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.NodePath;
import org.spongepowered.configurate.serialize.SerializationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Reads a config type out of a loaded file, refusing a bad value one key at a time.
 * <p>
 * A value that cannot be read as its type - a word where a number goes, a map where a list goes -
 * is not guessed at. It is replaced by the shipped value for that one key, the refusal is reported
 * with the key and the value, and the read is retried. Everything else the operator set still
 * applies.
 * <p>
 * A failing key inside an entry the operator added, which the shipped file does not have - a
 * webhook of theirs - costs that entry: it is left out with a warning naming the entry, the key and
 * what to write, and the other entries still load. Only when the shipped file has no value for a key
 * of its own does the whole read fail, which means the jar is wrong rather than the operator, or the
 * file is one the jar does not ship and that has to be complete.
 */
public final class ConfigMapping {

    /** More failures than any one file has keys means the shipped value is failing too; stop. */
    private static final int MAX_REFUSALS = 256;

    private ConfigMapping() {
    }

    /**
     * Reads a loaded file into its type: first answers for each key written with nothing after it
     * whose type has no empty value, and each key a file the jar does not ship lacks, then maps.
     */
    public static <T> @NotNull T read(
            @NotNull BundledYaml.Loaded loaded,
            @NotNull Class<T> type,
            @NotNull Consumer<String> refusal
    ) throws SerializationException {
        ConfigurationNode node = loaded.node();
        for (List<String> bare : loaded.bare()) {
            answerBare(node, loaded.shipped(), type, loaded.resourcePath(), bare, refusal);
        }
        return read(node, loaded.shipped(), type, loaded.resourcePath(), refusal);
    }

    public static <T> @NotNull T read(
            @NotNull ConfigurationNode node,
            @NotNull ConfigurationNode shipped,
            @NotNull Class<T> type,
            @NotNull String resourcePath,
            @NotNull Consumer<String> refusal
    ) throws SerializationException {
        for (int attempt = 0; attempt < MAX_REFUSALS; attempt++) {
            try {
                T value = node.get(type);
                if (value == null) {
                    throw new SerializationException(type, resourcePath + " read as nothing");
                }
                return value;
            } catch (SerializationException refused) {
                NodePath path = refused.path();
                if (path == null || path.size() == 0) {
                    throw refused;
                }
                List<Object> failing = elements(path);
                ConfigurationNode shippedValue = shipped.node(path);
                ConfigurationNode liveValue = node.node(path);
                if (shippedValue.virtual()) {
                    leaveOutOperatorEntry(node, shipped, type, resourcePath, failing, liveValue, refused, refusal);
                } else if (sameValue(shippedValue, liveValue)) {
                    throw refused;
                } else {
                    substituteShipped(resourcePath, failing, shippedValue, liveValue, refused, refusal);
                }
            }
        }
        throw new SerializationException(type, resourcePath + " kept failing after the shipped values were substituted");
    }

    /**
     * The failing key is one the shipped file does not have, so it is in an entry the operator added:
     * says so and leaves the whole entry out. Throws when it is in no such entry.
     */
    private static void leaveOutOperatorEntry(@NotNull ConfigurationNode node, @NotNull ConfigurationNode shipped,
                                              @NotNull Class<?> type, @NotNull String resourcePath, @NotNull List<Object> failing,
                                              @NotNull ConfigurationNode liveValue, @NotNull SerializationException refused,
                                              @NotNull Consumer<String> refusal) throws SerializationException {
        Optional<List<Object>> entry = operatorEntry(shipped, failing);
        if (entry.isEmpty()) {
            throw liveValue.virtual() ? missing(type, resourcePath, failing, refused) : refused;
        }
        List<Object> entryPath = entry.orElseThrow();
        refusal.accept(resourcePath + ": '" + joined(entryPath) + "' is left out, because "
                + problem(type, failing, entryPath.size(), node.node(entryPath.toArray()), liveValue, refused) + ".");
        node.node(entryPath.toArray()).raw(null);
    }

    /** The failing key is one the shipped file has: says what was wrong and takes the shipped value. */
    private static void substituteShipped(@NotNull String resourcePath, @NotNull List<Object> failing,
                                          @NotNull ConfigurationNode shippedValue, @NotNull ConfigurationNode liveValue,
                                          @NotNull SerializationException refused, @NotNull Consumer<String> refusal) {
        refusal.accept(resourcePath + ": '" + joined(failing) + "' " + (liveValue.virtual()
                ? "is not set"
                : "is set to '" + liveValue.raw() + "', which cannot be read (" + refused.rawMessage() + ")")
                + ". Using the shipped value '" + shippedValue.raw() + "' until it is corrected.");
        liveValue.from(shippedValue);
    }

    /**
     * A key written with nothing after it whose type has no empty value - a number, a switch, an
     * enum, a section. Reading it as zero or false would be a guess, so it takes the shipped value
     * with a warning; in an entry the operator added, which nothing ships, the entry is left out. In a
     * file the jar does not ship a number or a switch reads as zero or false, as one the file lacks
     * does, with a warning; anything else there fails the read.
     */
    private static void answerBare(@NotNull ConfigurationNode node, @NotNull ConfigurationNode shipped, @NotNull Class<?> type,
                                   @NotNull String resourcePath, @NotNull List<String> bare, @NotNull Consumer<String> refusal)
            throws SerializationException {
        ConfigurationNode live = node.node(bare.toArray());
        if (!live.virtual()) {
            return;
        }
        ConfigurationNode shippedValue = shipped.node(bare.toArray());
        if (!shippedValue.virtual()) {
            refusal.accept(resourcePath + ": '" + String.join(".", bare) + "' is not set. Using the shipped value '"
                    + shippedValue.raw() + "' until it is corrected.");
            live.from(shippedValue);
            return;
        }
        List<Object> path = new ArrayList<>(bare);
        Optional<List<Object>> entry = operatorEntry(shipped, path);
        if (entry.isEmpty()) {
            Class<?> read = ConfigKeys.typeAt(type, bare).map(ConfigKeys::rawClass).orElse(Object.class);
            String name = resourcePath + ": '" + String.join(".", bare) + "' is written with nothing after it";
            if (!read.isPrimitive()) {
                throw refusedAt(type, bare, name + ". Write a value for it.");
            }
            boolean isSwitch = read == boolean.class;
            refusal.accept(name + ", so it reads as " + (isSwitch ? "false. Write true or false." : "0. Write a number."));
            return;
        }
        List<Object> entryPath = entry.orElseThrow();
        String name = joined(entryPath);
        refusal.accept(resourcePath + ": '" + name + "' " + (entryPath.size() == path.size()
                ? "is written with nothing under it, so it is left out. Write its keys under it, indented, or delete it."
                : "is left out, because its '" + joined(path.subList(entryPath.size(), path.size()))
                        + "' is written with nothing after it. Write a value for it, or delete the entry."));
        node.node(entryPath.toArray()).raw(null);
    }

    /**
     * The entry the operator added that holds this path: the shallowest part of it the shipped file
     * has no key for, inside a section the shipped file has. Empty when the failing key is one the
     * shipped file's own section should have, or when nothing is shipped above it.
     */
    private static @NotNull Optional<List<Object>> operatorEntry(@NotNull ConfigurationNode shipped, @NotNull List<Object> path) {
        if (path.size() < 2 || shipped.node(path.getFirst()).virtual()) {
            return Optional.empty();
        }
        for (int depth = 2; depth <= path.size(); depth++) {
            List<Object> prefix = path.subList(0, depth);
            if (shipped.node(prefix.toArray()).virtual()) {
                return Optional.of(List.copyOf(prefix));
            }
        }
        return Optional.empty();
    }

    private static @NotNull List<Object> elements(@NotNull NodePath path) {
        List<Object> elements = new ArrayList<>();
        for (Object element : path) {
            elements.add(element);
        }
        return elements;
    }

    /** What is wrong with the failing key, and what to do, said from inside its entry. */
    private static @NotNull String problem(@NotNull Class<?> type, @NotNull List<Object> failing, int entryDepth,
                                           @NotNull ConfigurationNode entry, @NotNull ConfigurationNode liveValue,
                                           @NotNull SerializationException refused) {
        // A word or a number where a section goes is read as a section with nothing in it.
        if (!entry.isMap()) {
            return "it is not a section. Write its keys under it, indented, or delete it";
        }
        if (entryDepth == failing.size()) {
            return "it cannot be read (" + refused.rawMessage() + "). Correct it or delete it";
        }
        String name = joined(failing.subList(entryDepth, failing.size()));
        return liveValue.virtual()
                ? "it has no value for '" + name + "'. Write '" + name + ":' in it" + blankHint(type, failing) + ", or delete the entry"
                : "its '" + name + "' is set to '" + liveValue.raw() + "', which cannot be read (" + refused.rawMessage()
                        + "). Correct it or delete the entry";
    }

    /** How a key may be left empty, when its type has an empty value. */
    private static @NotNull String blankHint(@NotNull Class<?> type, @NotNull List<Object> path) {
        List<String> keys = path.stream().map(String::valueOf).toList();
        return ConfigKeys.emptyValueOf(type, keys).isPresent() ? ", blank to leave it empty" : " with a value";
    }

    /** A required key that neither the operator's file nor the shipped one has. */
    private static @NotNull SerializationException missing(@NotNull Class<?> type, @NotNull String resourcePath, @NotNull List<Object> path,
                                                           @NotNull SerializationException refused) {
        SerializationException missing = refusedAt(type, path.stream().map(String::valueOf).toList(), resourcePath + ": '"
                + joined(path) + "' is not in the file. Add it" + blankHint(type, path) + ".");
        missing.initCause(refused);
        return missing;
    }

    private static @NotNull SerializationException refusedAt(@NotNull Class<?> type, @NotNull List<String> path, @NotNull String message) {
        SerializationException refused = new SerializationException(type, message);
        NodePath at = NodePath.of(path.toArray());
        refused.initPath(() -> at);
        return refused;
    }

    private static boolean sameValue(@NotNull ConfigurationNode a, @NotNull ConfigurationNode b) {
        Object left = a.raw();
        Object right = b.raw();
        return left == null ? right == null : left.equals(right);
    }

    private static @NotNull String joined(@NotNull Iterable<?> path) {
        StringBuilder joined = new StringBuilder();
        for (Object element : path) {
            if (!joined.isEmpty()) {
                joined.append('.');
            }
            joined.append(element);
        }
        return joined.toString();
    }
}
