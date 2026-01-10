package net.democracycraft.homelandSecurity.internal.util.database.repo.load;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Objects;

/**
 * Captures generic type information at runtime.
 * <p>
 * Usage: {@code new TypeRef<List<UUID>>() {}}.
 */
public abstract class TypeRef<T> {

    private final Type type;
    private final Class<?> rawClass;

    protected TypeRef() {
        Type superType = getClass().getGenericSuperclass();
        if (!(superType instanceof ParameterizedType parameterizedType)) {
            throw new IllegalStateException("TypeRef must be created as an anonymous subclass, e.g. new TypeRef<List<UUID>>() {}; ");
        }
        this.type = parameterizedType.getActualTypeArguments()[0];
        this.rawClass = rawClassOf(this.type);
    }

    protected TypeRef(Type explicitType) {
        this.type = Objects.requireNonNull(explicitType, "explicitType");
        this.rawClass = rawClassOf(this.type);
    }

    public final Type type() {
        return type;
    }

    /**
     * Raw class of {@link #type()} (e.g. {@code List.class} for {@code List<UUID>}).
     * <p>
     * This exists partly to make the generic parameter {@code T} meaningful for tooling and callers.
     */
    public final Class<?> rawClass() {
        return rawClass;
    }

    /**
     * Returns {@link #rawClass()} but typed against {@code T} for tooling/IDE purposes.
     * <p>
     * Call as {@code ref.rawClass(Object.class)}.
     */
    @SuppressWarnings("unchecked")
    public final Class<? super T> rawClass(@SuppressWarnings("unused") Class<? super T> expected) {
        return (Class<? super T>) rawClass;
    }

    /**
     * Unchecked cast helper tied to {@code T}.
     * <p>
     * Note: Generic parameters are erased; this exists to make {@code T} meaningful in APIs.
     */
    @SuppressWarnings("unchecked")
    public final T cast(Object value) {
        return (T) value;
    }

    public final boolean isInstance(Object value) {
        return value == null || rawClass.isInstance(value);
    }

    private static Class<?> rawClassOf(Type type) {
        if (type instanceof Class<?> c) return c;
        if (type instanceof ParameterizedType pt) {
            Type raw = pt.getRawType();
            if (raw instanceof Class<?> c) return c;
        }
        return Object.class;
    }

    @Override
    public String toString() {
        return type.getTypeName();
    }
}
