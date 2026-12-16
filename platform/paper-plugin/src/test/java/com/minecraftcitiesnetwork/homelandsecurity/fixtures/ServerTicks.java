package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.jetbrains.annotations.NotNull;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

/**
 * A plugin whose scheduler runs nothing until the test says a tick has passed. A task handed to
 * {@code runTask}, or to {@code runTaskLater} for one tick, runs on the next {@link #tick()}.
 */
public final class ServerTicks {

    private final @NotNull Plugin plugin = Mockito.mock(Plugin.class);
    private final @NotNull Server server = Mockito.mock(Server.class);
    private final @NotNull List<Runnable> nextTick = new ArrayList<>();

    public ServerTicks() {
        BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.isEnabled()).thenReturn(true);
        Mockito.when(server.getScheduler()).thenReturn(scheduler);
        Mockito.when(scheduler.runTask(ArgumentMatchers.eq(plugin), ArgumentMatchers.any(Runnable.class)))
                .thenAnswer(call -> {
                    nextTick.add(call.getArgument(1));
                    return null;
                });
        Mockito.when(scheduler.runTaskLater(ArgumentMatchers.eq(plugin), ArgumentMatchers.any(Runnable.class), ArgumentMatchers.eq(1L)))
                .thenAnswer(call -> {
                    nextTick.add(call.getArgument(1));
                    return null;
                });
    }

    public @NotNull Plugin plugin() {
        return plugin;
    }

    /** The plugin's server, to answer {@code getPlayer} on. */
    public @NotNull Server server() {
        return server;
    }

    /** One server tick: runs what was scheduled before it began. */
    public void tick() {
        List<Runnable> due = List.copyOf(nextTick);
        nextTick.clear();
        due.forEach(Runnable::run);
    }

    public void ticks(int count) {
        for (int i = 0; i < count; i++) {
            tick();
        }
    }

    /** Whether nothing is waiting for a later tick. */
    public boolean idle() {
        return nextTick.isEmpty();
    }
}
