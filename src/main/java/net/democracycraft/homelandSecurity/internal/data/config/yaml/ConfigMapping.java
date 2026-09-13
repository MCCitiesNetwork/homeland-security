package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.NodePath;
import org.spongepowered.configurate.serialize.SerializationException;

import java.util.function.Consumer;

/**
 * Reads a config type out of a loaded file, refusing a bad value one key at a time.
 * <p>
 * A value that cannot be read as its type - a word where a number goes, a map where a list goes -
 * is not guessed at. It is replaced by the shipped value for that one key, the refusal is reported
 * with the key and the value, and the read is retried. Everything else the operator set still
 * applies. Only when the shipped file has no value for the failing key either does the whole read
 * fail, which means the jar is wrong rather than the operator.
 */
public final class ConfigMapping {

    /** More failures than any one file has keys means the shipped value is failing too; stop. */
    private static final int MAX_REFUSALS = 256;

    private ConfigMapping() {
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
                ConfigurationNode shippedValue = shipped.node(path);
                ConfigurationNode liveValue = node.node(path);
                if (shippedValue.virtual() || sameValue(shippedValue, liveValue)) {
                    throw refused;
                }
                refusal.accept(resourcePath + ": '" + joined(path) + "' is set to '" + liveValue.raw()
                        + "', which cannot be read (" + refused.rawMessage() + "). Using the shipped value '"
                        + shippedValue.raw() + "' until it is corrected.");
                liveValue.from(shippedValue);
            }
        }
        throw new SerializationException(type, resourcePath + " kept failing after the shipped values were substituted");
    }

    private static boolean sameValue(@NotNull ConfigurationNode a, @NotNull ConfigurationNode b) {
        Object left = a.raw();
        Object right = b.raw();
        return left == null ? right == null : left.equals(right);
    }

    private static @NotNull String joined(@NotNull NodePath path) {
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
