package com.minecraftcitiesnetwork.homelandsecurity.paper;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;

/**
 * What a failed boot does to the criminal record reads waiting for the jail history. The plugin class
 * cannot be constructed without a server, so its own {@code bootFailed} runs on a mock of it.
 */
class FailedBootTest {

    private final CompletableFuture<JailingManager> jailHistoryLoaded = new CompletableFuture<>();
    private HomelandSecurity plugin;

    @BeforeEach
    void aPluginStillBooting() throws ReflectiveOperationException {
        plugin = Mockito.mock(HomelandSecurity.class);
        Mockito.when(plugin.getLogger()).thenReturn(Loggers.quiet("FailedBootTest"));
        set("jailHistoryLoaded", jailHistoryLoaded);
    }

    @Test
    @DisplayName("a boot that fails before the jail is built ends the wait, since nothing else will")
    void aFailureBeforeTheJailEndsTheWait() throws ReflectiveOperationException {
        bootFails();

        Assertions.assertThat(jailHistoryLoaded).isCompletedExceptionally();
    }

    @Test
    @DisplayName("a boot that fails after the jail is built leaves the wait to the history still loading")
    void aFailureAfterTheJailLeavesTheWaitToItsHistory() throws ReflectiveOperationException {
        JailingManager jailing = Mockito.mock(JailingManager.class);
        set("jailingManagerOrNull", jailing);

        bootFails();

        Assertions.assertThat(jailHistoryLoaded).isNotDone();
        jailHistoryLoaded.complete(jailing);
        Assertions.assertThat(jailHistoryLoaded).isCompletedWithValue(jailing);
    }

    private void bootFails() throws ReflectiveOperationException {
        Method bootFailed = HomelandSecurity.class.getDeclaredMethod("bootFailed", Throwable.class);
        bootFailed.setAccessible(true);
        bootFailed.invoke(plugin, new IllegalStateException("a stage failed"));
    }

    private void set(String name, Object value) throws ReflectiveOperationException {
        Field field = HomelandSecurity.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }
}
