package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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

    private ConfigKeys() {
    }

    public static @NotNull List<Key> declared(@NotNull Class<?> type) {
        List<Key> keys = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (type.isRecord()) {
            for (RecordComponent component : type.getRecordComponents()) {
                Setting setting = settingOn(type, component);
                String name = keyName(setting, component.getName());
                if (seen.add(name)) {
                    keys.add(new Key(name, component.getType().getSimpleName()));
                }
            }
            return keys;
        }
        List<Class<?>> chain = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            chain.addFirst(current);
        }
        for (Class<?> current : chain) {
            for (Field field : current.getDeclaredFields()) {
                if ((field.getModifiers() & (Modifier.STATIC | Modifier.TRANSIENT)) != 0) {
                    continue;
                }
                Setting setting = field.getAnnotation(Setting.class);
                String name = keyName(setting, field.getName());
                if (seen.add(name)) {
                    keys.add(new Key(name, field.getType().getSimpleName()));
                }
            }
        }
        return keys;
    }

    /** Wherever the annotation landed: a record component's annotation is copied to its field, parameter or accessor by target. */
    private static @Nullable Setting settingOn(@NotNull Class<?> type, @NotNull RecordComponent component) {
        Setting setting = component.getAnnotation(Setting.class);
        if (setting != null) {
            return setting;
        }
        try {
            setting = type.getDeclaredField(component.getName()).getAnnotation(Setting.class);
        } catch (NoSuchFieldException ignored) {
            // every record component has a field of its name
        }
        return setting != null ? setting : component.getAccessor().getAnnotation(Setting.class);
    }

    private static @NotNull String keyName(@Nullable Setting setting, @NotNull String javaName) {
        return setting != null && !setting.value().isEmpty() ? setting.value() : javaName;
    }
}
