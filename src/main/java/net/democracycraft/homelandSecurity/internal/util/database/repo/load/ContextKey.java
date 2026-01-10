package net.democracycraft.homelandSecurity.internal.util.database.repo.load;

import org.jetbrains.annotations.NotNull;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Typed key for {@link InvestigationLoadContext}.
 * <p>
 * {@code T} is compile-time typing (what callers can put/get).
 * {@link TypeRef} captures the full generic {@link Type} for diagnostics and optional runtime validation.
 */
public final class ContextKey<T> {

    private final String debugName;
    private final Type type;
    private final Class<?> rawType;
    private final Predicate<Object> runtimeValidator;

    public ContextKey(@NotNull TypeRef<T> typeRef) {
        this(null, typeRef, null);
    }

    public ContextKey(String debugName, @NotNull TypeRef<T> typeRef) {
        this(debugName, typeRef, null);
    }

    public ContextKey(String debugName, @NotNull TypeRef<T> typeRef, Predicate<Object> runtimeValidator) {
        this.debugName = debugName;
        this.type = Objects.requireNonNull(typeRef, "typeRef").type();
        this.rawType = rawClass(this.type);
        this.runtimeValidator = runtimeValidator;
    }

    /** Convenience for non-generic types. */
    public static <T> ContextKey<T> of(@NotNull Class<T> type) {
        return new ContextKey<>(null, new TypeRef<>(type) {
        });
    }

    /**
     * Convenience for {@code List<E>} with optional element validation.
     * <p>
     * Note: Java erasure prevents perfect enforcement; this adds a best-effort runtime check.
     */
    public static <E> ContextKey<java.util.List<E>> listOf(@NotNull Class<E> elementType) {
        Type listType = new ParameterizedType() {
            @Override public Type @NotNull [] getActualTypeArguments() { return new Type[]{elementType}; }
            @Override public @NotNull Type getRawType() { return java.util.List.class; }
            @Override public Type getOwnerType() { return null; }
            @Override public String getTypeName() { return "java.util.List<" + elementType.getTypeName() + ">"; }
        };

        Predicate<Object> validator = v -> {
            if (!(v instanceof java.util.List<?> list)) return false;
            for (Object o : list) {
                if (o != null && !elementType.isInstance(o)) return false;
            }
            return true;
        };

        return new ContextKey<>(null, new TypeRef<>(listType) {
        }, validator);
    }

    /** Convenience for {@code Map<K,V>} with optional key/value validation. */
    public static <K, V> ContextKey<Map<K, V>> mapOf(@NotNull Class<K> keyType, @NotNull Class<V> valueType) {
        Type mapType = new ParameterizedType() {
            @Override public Type @NotNull [] getActualTypeArguments() { return new Type[]{keyType, valueType}; }
            @Override public @NotNull Type getRawType() { return Map.class; }
            @Override public Type getOwnerType() { return null; }
            @Override public String getTypeName() { return "java.util.Map<" + keyType.getTypeName() + "," + valueType.getTypeName() + ">"; }
        };

        Predicate<Object> validator = v -> {
            if (!(v instanceof Map<?, ?> map)) return false;
            for (var e : map.entrySet()) {
                Object k = e.getKey();
                Object val = e.getValue();
                if (k != null && !keyType.isInstance(k)) return false;
                if (val != null && !valueType.isInstance(val)) return false;
            }
            return true;
        };

        return new ContextKey<>(null, new TypeRef<Map<K, V>>(mapType) {}, validator);
    }

    public String debugName() {
        return debugName;
    }

    public Type type() {
        return type;
    }

    Class<?> rawType() {
        return rawType;
    }

    Predicate<Object> runtimeValidator() {
        return runtimeValidator;
    }

    private static Class<?> rawClass(Type type) {
        if (type instanceof Class<?> c) return c;
        if (type instanceof ParameterizedType pt) {
            Type raw = pt.getRawType();
            if (raw instanceof Class<?> c) return c;
        }
        return Object.class;
    }

    @Override
    public String toString() {
        if (debugName != null) return "ContextKey{" + debugName + ", type=" + type.getTypeName() + "}";
        return "ContextKey{type=" + type.getTypeName() + "}";
    }
}
