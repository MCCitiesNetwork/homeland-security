package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerEffectTool;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import org.assertj.core.api.Assertions;
import org.bukkit.event.player.PlayerInteractEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** The registry answers from its own maps, on the main thread that asked, never on the common pool, and refuses any other thread. */
class ToolRegistryEffectsTest {

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Class<? extends PlayerEffectTool<?>> CUFFS_TYPE = (Class) PlayerEffectTool.class;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static PlayerEffectTool<?> tool(AtomicReference<Thread> removedOn) {
        PlayerEffectTool tool = Mockito.mock(PlayerEffectTool.class);
        Mockito.when(tool.namespaceKey()).thenReturn(HomelandSecurityNamespacedKey.of("handcuffs"));
        Mockito.when(tool.eventClass()).thenReturn(PlayerInteractEvent.class);
        Mockito.doAnswer(call -> {
            removedOn.set(Thread.currentThread());
            return null;
        }).when(tool).onEffectRemoved(Mockito.any(UUID.class));
        return tool;
    }

    @Test
    @DisplayName("an effect is put, asked about and removed on the calling thread, each answered at once")
    void effectsRunOnTheCallingThread() {
        ToolRegistryImp registry = new ToolRegistryImp(Loggers.quiet("ToolRegistryEffectsTest"), () -> true);
        AtomicReference<Thread> removedOn = new AtomicReference<>();
        PlayerEffectTool<?> cuffs = tool(removedOn);
        registry.registerTool(cuffs);

        registry.putEffect(Players.ALICE, cuffs, 60_000L);
        Assertions.assertThat(registry.isPlayerUnderEffect(Players.ALICE, CUFFS_TYPE)).isTrue();
        Assertions.assertThat(registry.getRemainingEffectTime(Players.ALICE, CUFFS_TYPE)).isPresent();
        Assertions.assertThat(registry.getPlayersUnderEffect(CUFFS_TYPE)).containsExactly(Players.ALICE);

        registry.removeEffect(Players.ALICE, cuffs);
        Assertions.assertThat(removedOn.get()).as("the tool was told on the thread that removed it").isSameAs(Thread.currentThread());
        Assertions.assertThat(registry.isPlayerUnderEffect(Players.ALICE, CUFFS_TYPE)).isFalse();
    }

    @Test
    @DisplayName("a call from any other thread than the main one is refused before it reads or changes a map")
    void offTheMainThreadIsRefused() {
        AtomicReference<Thread> removedOn = new AtomicReference<>();
        PlayerEffectTool<?> cuffs = tool(removedOn);
        ToolRegistryImp registry = new ToolRegistryImp(Loggers.quiet("ToolRegistryEffectsTest"), () -> false);

        Assertions.assertThatThrownBy(() -> registry.registerTool(cuffs)).isInstanceOf(IllegalStateException.class);
        Assertions.assertThatThrownBy(() -> registry.putEffect(Players.ALICE, cuffs, 60_000L))
                .isInstanceOf(IllegalStateException.class);
        Assertions.assertThatThrownBy(() -> registry.isPlayerUnderEffect(Players.ALICE, CUFFS_TYPE))
                .isInstanceOf(IllegalStateException.class);
        Assertions.assertThatThrownBy(registry::allTools).isInstanceOf(IllegalStateException.class);
    }
}
