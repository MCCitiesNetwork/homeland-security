package com.minecraftcitiesnetwork.homelandsecurity.command;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import org.jetbrains.annotations.NotNull;

/**
 * Who may run a command, as Brigadier asks it.
 * <p>
 * A requirement is checked when the command runs and again every time the server sends a player
 * its command list, so it must be a permission check and nothing dearer.
 */
public final class CommandGates {

    private CommandGates() {
    }

    /** A sender holding any one of {@code permissions}. */
    public static @NotNull Predicate<CommandSourceStack> anyOf(HomelandSecurityPermission @NotNull ... permissions) {
        return anyOf(List.of(permissions));
    }

    /** {@link #anyOf(HomelandSecurityPermission...)}, for a rule held as a list. */
    public static @NotNull Predicate<CommandSourceStack> anyOf(@NotNull Collection<HomelandSecurityPermission> permissions) {
        List<HomelandSecurityPermission> any = List.copyOf(permissions);
        return source -> any.stream().anyMatch(permission -> permission.has(source.getSender()));
    }

    /** A sender holding every one of {@code permissions}. */
    public static @NotNull Predicate<CommandSourceStack> allOf(HomelandSecurityPermission @NotNull ... permissions) {
        return allOf(List.of(permissions));
    }

    /** {@link #allOf(HomelandSecurityPermission...)}, for a rule held as a list. */
    public static @NotNull Predicate<CommandSourceStack> allOf(@NotNull Collection<HomelandSecurityPermission> permissions) {
        List<HomelandSecurityPermission> all = List.copyOf(permissions);
        return source -> all.stream().allMatch(permission -> permission.has(source.getSender()));
    }
}
