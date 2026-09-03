package net.democracycraft.homelandSecurity.fixtures;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;

/**
 * A {@code JavaPlugin} that exists only to satisfy DemocracyLib's {@code MySQLManager}, which uses
 * one for its logger and its scheduler and nothing else.
 * <p>
 * The scheduler runs the task on the calling thread. That is what makes every {@code *Async}
 * repository method complete before it returns, so a database test needs no {@code join} with a
 * timeout and cannot flake on a slow machine. {@code MySQLManager} discards the returned task, so
 * answering null costs nothing.
 */
public final class PluginStub {

    private PluginStub() {
    }

    public static JavaPlugin create() {
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTaskAsynchronously(any(), any(Runnable.class)))
                .thenAnswer(invocation -> {
                    invocation.getArgument(1, Runnable.class).run();
                    return null;
                });

        Server server = mock(Server.class);
        when(server.getScheduler()).thenReturn(scheduler);

        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("HomelandSecurityTest"));
        return plugin;
    }
}
