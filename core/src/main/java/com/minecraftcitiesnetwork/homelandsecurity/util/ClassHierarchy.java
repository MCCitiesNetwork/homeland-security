package com.minecraftcitiesnetwork.homelandsecurity.util;

import java.util.HashSet;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * Walks a class up to a bound. The registries index each entry under every type it can be asked
 * for by, so that a query for an interface finds what implements it.
 */
public final class ClassHierarchy {

    private ClassHierarchy() {
    }

    /**
     * The class itself, its superclasses, and the interfaces that extend {@code bound}, each as far
     * up as {@code bound} reaches. The walk stops at the first superclass that is not under the
     * bound, so {@link Object} and unrelated interfaces are left out.
     *
     * @param bound the type every answer has to be assignable to, itself included
     * @param start the class to start from
     * @param <Bound> the type {@code bound} stands for
     * @return the types found, empty when {@code start} is not under {@code bound}
     */
    @SuppressWarnings("unchecked")
    public static <Bound> @NotNull Set<Class<? extends Bound>> within(@NotNull Class<?> bound, @NotNull Class<?> start) {
        Set<Class<?>> found = new HashSet<>();
        collect(bound, start, found);
        Set<Class<? extends Bound>> types = new HashSet<>();
        for (Class<?> type : found) {
            types.add((Class<? extends Bound>) type);
        }
        return types;
    }

    private static void collect(@NotNull Class<?> bound, @NotNull Class<?> start, @NotNull Set<Class<?>> found) {
        Class<?> current = start;
        while (current != null && bound.isAssignableFrom(current)) {
            if (!found.add(current)) {
                return;
            }
            collectAll(bound, current.getInterfaces(), found);
            current = current.getSuperclass();
        }
    }

    private static void collectAll(@NotNull Class<?> bound, Class<?> @NotNull [] starts, @NotNull Set<Class<?>> found) {
        for (Class<?> start : starts) {
            collect(bound, start, found);
        }
    }
}
