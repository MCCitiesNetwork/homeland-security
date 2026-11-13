package net.democracycraft.homelandSecurity.internal.util.permission;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Who may see something that belongs to one player, such as a record or a bail: the owner with any
 * of {@code self}, anybody else with {@code other}. The screen and its command read the same rule.
 *
 * @param self  any one of these lets a player see their own
 * @param other lets a player see anybody else's; it covers their own only where {@code self} lists it
 */
public record SelfOrOther(@NotNull List<HomelandSecurityPermission> self, @NotNull HomelandSecurityPermission other) {

    /** {@code self} for your own, {@code other} for anybody else's. */
    public static @NotNull SelfOrOther of(@NotNull HomelandSecurityPermission self,
                                          @NotNull HomelandSecurityPermission other) {
        return new SelfOrOther(List.of(self), other);
    }

    /** Whether {@code viewer} may see their own ({@code own}) or somebody else's. */
    public boolean allows(@NotNull Permissible viewer, boolean own) {
        return own ? self.stream().anyMatch(permission -> permission.has(viewer)) : other.has(viewer);
    }

    /** Whether {@code viewer} may see what belongs to {@code owner}. */
    public boolean allows(@NotNull Player viewer, @NotNull UUID owner) {
        return allows(viewer, viewer.getUniqueId().equals(owner));
    }

    /** Every permission in the rule: what a command needs any one of before it knows whose was asked for. */
    public @NotNull List<HomelandSecurityPermission> any() {
        return Stream.concat(self.stream(), Stream.of(other)).distinct().toList();
    }
}
