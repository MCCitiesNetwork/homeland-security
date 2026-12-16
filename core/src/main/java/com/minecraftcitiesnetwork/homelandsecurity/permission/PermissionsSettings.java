package com.minecraftcitiesnetwork.homelandsecurity.permission;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;
import java.util.Objects;

/**
 * Permission groups applied on jail transitions. Both lists hold LuckPerms group names; a blank
 * list disables that side (a list the file lacks is filled from the shipped one). The service applying them is best effort - without
 * LuckPerms the lists are simply ignored, warned once in console.
 */
@ConfigSerializable
public record PermissionsSettings(
        @Setting("jailed-groups") @Required @NotNull List<String> jailedGroups,
        @Setting("fugitive-groups") @Required @NotNull List<String> fugitiveGroups,
        @Setting("wanted-groups") @Required @NotNull List<String> wantedGroups
) {

    public PermissionsSettings {
        jailedGroups = sanitized(jailedGroups);
        fugitiveGroups = sanitized(fugitiveGroups);
        wantedGroups = sanitized(wantedGroups);
    }

    /** A copy without blank entries: a sloppy yml entry must not become an empty group name. */
    private static @NotNull List<String> sanitized(@NotNull List<String> raw) {
        return raw.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .toList();
    }
}
