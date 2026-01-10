package net.democracycraft.homelandSecurity.internal.util.database.repo.load;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Typed in-memory store shared by load modules.
 */
public final class InvestigationLoadContext {

    private final Map<Object, Object> data = new HashMap<>();

    /** Store by typed key (preferred). */
    public <T> void put(@NotNull ContextKey<T> key, @NotNull T value) {
        data.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
    }

    /** Retrieve by typed key (preferred). */
    public <T> T get(@NotNull ContextKey<T> key) {
        Object v = data.get(Objects.requireNonNull(key, "key"));
        if (v == null) return null;

        Class<?> raw = key.rawType();
        if (raw != Object.class && !raw.isInstance(v)) {
            throw new ClassCastException("Context value for " + key + " is " + v.getClass().getName() + ", expected " + raw.getName());
        }

        var validator = key.runtimeValidator();
        if (validator != null && !validator.test(v)) {
            throw new IllegalStateException("Context value for " + key + " failed validation (type=" + v.getClass().getName() + ")");
        }

        return (T) v;
    }

    /**
     * Store by an arbitrary owner-scoped token.
     * Useful when you don't want a globally hardcoded key class.
     */
    public void put(@NotNull Object token, @NotNull Object value) {
        data.put(Objects.requireNonNull(token, "token"), Objects.requireNonNull(value, "value"));
    }

    /** Retrieve by owner-scoped token + expected type. */
    public <T> T get(@NotNull Object token, @NotNull Class<T> type) {
        Object v = data.get(Objects.requireNonNull(token, "token"));
        if (v == null) return null;
        return type.cast(v);
    }
}
