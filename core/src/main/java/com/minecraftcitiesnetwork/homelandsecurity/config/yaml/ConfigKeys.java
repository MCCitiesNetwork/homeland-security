package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The YAML keys a config type reads, taken from its {@code @Setting} annotations.
 * <p>
 * The same answer Configurate's object mapper arrives at, computed without a node: what
 * {@code /hs admin config} lists, and what the shipped-config test compares against each file.
 * The mapper's own {@code FieldData} is no shortcut here - its {@code name()} is the Java name, and
 * the key an {@code @Setting} gives is applied by a node resolver as the mapper reads.
 */
public final class ConfigKeys {

    /** One key and the Java type it is read as. */
    public record Key(@NotNull String name, @NotNull String typeName) {
    }

    /** One key and the declared type it is read as, type arguments included. */
    private record Declared(@NotNull String name, @NotNull Type type) {
    }

    private ConfigKeys() {
    }

    public static @NotNull List<Key> declared(@NotNull Class<?> type) {
        List<Key> keys = new ArrayList<>();
        for (Declared key : declaredTypes(type)) {
            keys.add(new Key(key.name(), rawClass(key.type()).getSimpleName()));
        }
        return keys;
    }

    /**
     * The declared type of the key at this path, read down from {@code type}: through each config
     * type by its keys, and through a map by its value type. Empty for a path the type does not read.
     */
    public static @NotNull Optional<Type> typeAt(@NotNull Class<?> type, @NotNull List<String> path) {
        Type current = type;
        for (String element : path) {
            Class<?> raw = rawClass(current);
            if (Map.class.isAssignableFrom(raw)) {
                if (!(current instanceof ParameterizedType map) || map.getActualTypeArguments().length != 2) {
                    return Optional.empty();
                }
                current = map.getActualTypeArguments()[1];
            } else if (isConfigType(raw)) {
                Optional<Type> found = keyType(raw, element);
                if (found.isEmpty()) {
                    return Optional.empty();
                }
                current = found.orElseThrow();
            } else {
                return Optional.empty();
            }
        }
        return Optional.of(current);
    }

    private static @NotNull Optional<Type> keyType(@NotNull Class<?> type, @NotNull String name) {
        return declaredTypes(type).stream().filter(key -> key.name().equals(name)).map(Declared::type).findFirst();
    }

    /**
     * The empty value of the type the key at this path is read as - an empty string, list or map -
     * or empty when it has none: a number, a switch, an enum, a section, or a path the type does not read.
     */
    public static @NotNull Optional<Object> emptyValueOf(@NotNull Class<?> type, @NotNull List<String> path) {
        Class<?> read = typeAt(type, path).map(ConfigKeys::rawClass).orElse(Object.class);
        if (read == String.class) {
            return Optional.of("");
        }
        if (Collection.class.isAssignableFrom(read)) {
            return Optional.of(new ArrayList<>());
        }
        if (Map.class.isAssignableFrom(read)) {
            return Optional.of(new LinkedHashMap<>());
        }
        return Optional.empty();
    }

    /** The path of every key the type reads, through the sections it declares. A map's entries are not keys of the type. */
    public static @NotNull List<List<String>> keyPaths(@NotNull Class<?> type) {
        List<List<String>> paths = new ArrayList<>();
        addKeyPaths(type, List.of(), paths);
        return paths;
    }

    private static void addKeyPaths(@NotNull Class<?> type, @NotNull List<String> prefix, @NotNull List<List<String>> paths) {
        for (Declared key : declaredTypes(type)) {
            List<String> path = new ArrayList<>(prefix);
            path.add(key.name());
            Class<?> raw = rawClass(key.type());
            if (isConfigType(raw)) {
                addKeyPaths(raw, path, paths);
            } else {
                paths.add(List.copyOf(path));
            }
        }
    }

    /** The class a declared type erases to; {@code Object} for a type variable or a wildcard. */
    public static @NotNull Class<?> rawClass(@NotNull Type type) {
        if (type instanceof Class<?> plain) {
            return plain;
        }
        if (type instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> raw) {
            return raw;
        }
        return Object.class;
    }

    /** Whether the type is read key by key: a record, or a class marked {@code @ConfigSerializable}. */
    public static boolean isConfigType(@NotNull Class<?> type) {
        return type.isRecord() || type.isAnnotationPresent(ConfigSerializable.class);
    }

    private static @NotNull List<Declared> declaredTypes(@NotNull Class<?> type) {
        List<Declared> keys = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (type.isRecord()) {
            for (RecordComponent component : type.getRecordComponents()) {
                String name = settingOn(type, component)
                        .map(setting -> keyName(setting, component.getName()))
                        .orElse(component.getName());
                if (seen.add(name)) {
                    keys.add(new Declared(name, component.getGenericType()));
                }
            }
            return keys;
        }
        List<Class<?>> chain = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            chain.addFirst(current);
        }
        for (Class<?> current : chain) {
            addFieldKeys(current, seen, keys);
        }
        return keys;
    }

    private static void addFieldKeys(@NotNull Class<?> type, @NotNull Set<String> seen, @NotNull List<Declared> keys) {
        for (Field field : type.getDeclaredFields()) {
            if ((field.getModifiers() & (Modifier.STATIC | Modifier.TRANSIENT)) != 0) {
                continue;
            }
            String name = Optional.ofNullable(field.getAnnotation(Setting.class))
                    .map(setting -> keyName(setting, field.getName()))
                    .orElse(field.getName());
            if (seen.add(name)) {
                keys.add(new Declared(name, field.getGenericType()));
            }
        }
    }

    /** Wherever the annotation landed: a record component's annotation is copied to its field, parameter or accessor by target. */
    private static @NotNull Optional<Setting> settingOn(@NotNull Class<?> type, @NotNull RecordComponent component) {
        Setting setting = component.getAnnotation(Setting.class);
        if (setting != null) {
            return Optional.of(setting);
        }
        try {
            setting = type.getDeclaredField(component.getName()).getAnnotation(Setting.class);
        } catch (NoSuchFieldException ignored) {
            // every record component has a field of its name
        }
        return Optional.ofNullable(setting != null ? setting : component.getAccessor().getAnnotation(Setting.class));
    }

    private static @NotNull String keyName(@NotNull Setting setting, @NotNull String javaName) {
        return setting.value().isEmpty() ? javaName : setting.value();
    }
}
