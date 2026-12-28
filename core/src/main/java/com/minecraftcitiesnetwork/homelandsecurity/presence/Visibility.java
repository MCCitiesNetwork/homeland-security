package com.minecraftcitiesnetwork.homelandsecurity.presence;

import com.minecraftcitiesnetwork.homelandsecurity.api.presence.PresenceFilter;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Who counts as online to whom: a player the server has online, and whom every {@link PresenceFilter}
 * lets the viewer see. Ask this, not the server, before telling one player that another is here.
 */
public final class Visibility {

    private final @NotNull Server server;
    private final @NotNull Supplier<? extends Collection<PresenceFilter>> filters;

    /** @param filters the filters to ask, read each time */
    public Visibility(@NotNull Server server, @NotNull Supplier<? extends Collection<PresenceFilter>> filters) {
        this.server = Objects.requireNonNull(server, "server");
        this.filters = Objects.requireNonNull(filters, "filters");
    }

    /** Asks the filters registered with the server's services at the time of each question. */
    public static @NotNull Visibility of(@NotNull Server server) {
        return new Visibility(server, () -> server.getServicesManager().getRegistrations(PresenceFilter.class).stream()
                .map(RegisteredServiceProvider::getProvider)
                .toList());
    }

    /** Whether the player is hidden from anyone at all. */
    public boolean isHidden(@NotNull UUID player) {
        return filters.get().stream().anyMatch(filter -> filter.isHidden(player));
    }

    /** Whether the viewer may know that the target is online. A player always sees themselves. */
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return viewer.equals(target) || filters.get().stream().allMatch(filter -> filter.canSee(viewer, target));
    }

    /** Whether the viewer may know that the target is online. The console sees everybody. */
    public boolean canSee(@NotNull CommandSender viewer, @NotNull Player target) {
        return !(viewer instanceof Player player) || canSee(player.getUniqueId(), target.getUniqueId());
    }

    /** The player with this id, when they are online to the viewer. */
    public @NotNull Optional<Player> find(@NotNull CommandSender viewer, @NotNull UUID target) {
        return Optional.ofNullable(server.getPlayer(target)).filter(player -> canSee(viewer, player));
    }

    /** The player with exactly this name, when they are online to the viewer. */
    public @NotNull Optional<Player> findExact(@NotNull CommandSender viewer, @NotNull String name) {
        return Optional.ofNullable(server.getPlayerExact(name)).filter(player -> canSee(viewer, player));
    }
}
