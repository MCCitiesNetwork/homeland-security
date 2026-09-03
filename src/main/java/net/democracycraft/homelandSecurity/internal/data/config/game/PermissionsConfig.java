package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Permission groups applied on jail transitions. Both lists hold LuckPerms group names; an empty
 * or missing list disables that side. The service applying them is best effort - without
 * LuckPerms the lists are simply ignored, warned once in console.
 */
@Configurable(name = "GeneratedPermissionsConfig")
public class PermissionsConfig {

    @ConfigValue(fieldName = "jailed-groups", comment = "LuckPerms groups added to a player when they are jailed and removed when their sentence ends, whoever ends it. Leave empty for none.")
    private final List<String> jailedGroups;

    @ConfigValue(fieldName = "fugitive-groups", comment = "LuckPerms groups added to a player when they are flagged fugitive and removed when the flag clears - recapture or release. Leave empty for none.")
    private final List<String> fugitiveGroups;

    @ConfigValue(fieldName = "wanted-groups", comment = "LuckPerms groups added to a player when their wanted level rises above zero and removed when it returns to zero, however either happens. Leave empty for none.")
    private final List<String> wantedGroups;

    public PermissionsConfig(
            @Nullable List<String> jailedGroups,
            @Nullable List<String> fugitiveGroups,
            @Nullable List<String> wantedGroups
    ) {
        this.jailedGroups = jailedGroups;
        this.fugitiveGroups = fugitiveGroups;
        this.wantedGroups = wantedGroups;
    }

    public PermissionsConfig(@NotNull GeneratedPermissionsConfig generated) {
        this(generated.getJailedGroups(), generated.getFugitiveGroups(), generated.getWantedGroups());
    }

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
