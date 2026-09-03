package net.democracycraft.homelandSecurity.database;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.concurrent.atomic.AtomicBoolean;
import net.democracycraft.homelandSecurity.fixtures.PluginStub;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Checks the two assumptions the database tests are built on, without needing a database.
 * <p>
 * Both are the kind of thing that is either true or wastes a day: {@code JavaPlugin.getServer()} is
 * final in Bukkit, and DemocracyLib's {@code MySQLManager} runs every query through
 * {@code getServer().getScheduler().runTaskAsynchronously(...)}. If a scheduler stub can be made to
 * run the task inline, every {@code *Async} repository method completes synchronously and the
 * database tests need no waiting and cannot flake.
 */
class PluginStubTest {

    @Test
    @DisplayName("a JavaPlugin can be stubbed without a server")
    void aJavaPluginCanBeStubbed() {
        JavaPlugin plugin = PluginStub.create();

        assertThat(plugin.getServer()).isNotNull();
        assertThat(plugin.getLogger()).isNotNull();
        assertThat(plugin.getServer().getScheduler()).isNotNull();
    }

    @Test
    @DisplayName("the stubbed scheduler runs the task on the calling thread")
    void theStubbedSchedulerRunsInline() {
        JavaPlugin plugin = PluginStub.create();
        AtomicBoolean ran = new AtomicBoolean();

        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> ran.set(true));

        assertThat(ran)
                .as("running inline is what makes every DAO future complete before it is returned")
                .isTrue();
    }

}
