package com.minecraftcitiesnetwork.homelandsecurity.permission;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.PermissionService;
import com.minecraftcitiesnetwork.homelandsecurity.guide.DirectionServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Delegates permission mutations to the running LuckPerms plugin.
 * <p>
 * Integration behind a feature gate, like {@link DirectionServiceImp}: without LuckPerms every
 * call is a quiet no-op, warned once. Mutations go through LuckPerms' own user modifier, which
 * loads, edits and saves the user whether they are online or offline - group changes made while
 * a prisoner is away are simply there when they return.
 * <p>
 * LuckPerms types are named only inside the nested {@link LuckPermsBridge}, loaded on first use
 * behind the enabled-plugin gate, so this class stays loadable when LuckPerms is absent.
 */
public final class PermissionServiceImp implements PermissionService {

    private static final @NotNull String LUCKPERMS_PLUGIN_NAME = "LuckPerms";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;

    /** Keeps the missing-plugin complaint to once per server session. */
    private final @NotNull AtomicBoolean warnedMissingLuckPerms = new AtomicBoolean();

    public PermissionServiceImp(@NotNull Plugin plugin, @NotNull Logger logger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
    }

    @Override
    public boolean isAvailable() {
        Plugin luckPerms = plugin.getServer().getPluginManager().getPlugin(LUCKPERMS_PLUGIN_NAME);
        return luckPerms != null && luckPerms.isEnabled();
    }

    @Override
    public @NotNull CompletableFuture<Void> addToGroups(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> groupNames) {
        return mutate(playerUniqueIdentifier, groupNames, true, true);
    }

    @Override
    public @NotNull CompletableFuture<Void> removeFromGroups(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> groupNames) {
        return mutate(playerUniqueIdentifier, groupNames, true, false);
    }

    @Override
    public @NotNull CompletableFuture<Void> addPermissions(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> permissions) {
        return mutate(playerUniqueIdentifier, permissions, false, true);
    }

    @Override
    public @NotNull CompletableFuture<Void> removePermissions(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> permissions) {
        return mutate(playerUniqueIdentifier, permissions, false, false);
    }

    private @NotNull CompletableFuture<Void> mutate(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull Collection<String> names,
            boolean asGroups,
            boolean add
    ) {
        List<String> cleaned = names.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .toList();
        if (cleaned.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        if (!isAvailable()) {
            if (warnedMissingLuckPerms.compareAndSet(false, true)) {
                StyledLog.warn(logger, "Permissions",
                        "LuckPerms is not installed or not enabled; permission group changes will be ignored until it is.");
            }
            return CompletableFuture.completedFuture(null);
        }

        try {
            return LuckPermsBridge.mutate(playerUniqueIdentifier, cleaned, asGroups, add)
                    .exceptionally(luckPermsFailed -> {
                        StyledLog.warn(logger, "Permissions", "LuckPerms failed while updating " + playerUniqueIdentifier, luckPermsFailed);
                        return null;
                    });
        } catch (RuntimeException | LinkageError luckPermsUnreachable) {
            StyledLog.warn(logger, "Permissions", "LuckPerms could not be reached", luckPermsUnreachable);
            return CompletableFuture.completedFuture(null);
        }
    }

    /** The only place LuckPerms classes are named, so they resolve only behind the gate. */
    private static final class LuckPermsBridge {

        private LuckPermsBridge() {
        }

        static @NotNull CompletableFuture<Void> mutate(
                @NotNull UUID playerUniqueIdentifier,
                @NotNull List<String> names,
                boolean asGroups,
                boolean add
        ) {
            LuckPerms luckPerms = LuckPermsProvider.get();
            return luckPerms.getUserManager().modifyUser(playerUniqueIdentifier, user -> {
                for (String name : names) {
                    Node node = asGroups
                            ? InheritanceNode.builder(name).build()
                            : Node.builder(name).build();
                    if (add) {
                        user.data().add(node);
                    } else {
                        user.data().remove(node);
                    }
                }
            });
        }
    }
}
