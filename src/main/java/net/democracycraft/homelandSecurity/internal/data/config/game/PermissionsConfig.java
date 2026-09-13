package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Permission groups applied on jail transitions. Both lists hold LuckPerms group names; an empty
 * or missing list disables that side. The service applying them is best effort - without
 * LuckPerms the lists are simply ignored, warned once in console.
 */
@ConfigSerializable
public record PermissionsConfig(
        @Setting("jailed-groups") List<String> jailedGroups,
        @Setting("fugitive-groups") List<String> fugitiveGroups,
        @Setting("wanted-groups") List<String> wantedGroups
) {

    public @NotNull List<String> getJailedGroups() {
        return sanitized(jailedGroups);
    }

    public @NotNull List<String> getFugitiveGroups() {
        return sanitized(fugitiveGroups);
    }

    public @NotNull List<String> getWantedGroups() {
        return sanitized(wantedGroups);
    }

    /** Null-safe copy without blanks: a sloppy yml entry must not become an empty group name. */
    private static @NotNull List<String> sanitized(@Nullable List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .toList();
    }
}
