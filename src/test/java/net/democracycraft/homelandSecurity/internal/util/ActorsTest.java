package net.democracycraft.homelandSecurity.internal.util;

import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;

class ActorsTest {

    @Test
    void aPlayerIsWrittenWithTheirName() {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getName()).thenReturn("Steve");

        assertThat(Actors.identifier(player)).isEqualTo("player:Steve");
    }

    @Test
    void theConsoleIsWrittenAsAdminConsole() {
        assertThat(Actors.identifier(Mockito.mock(ConsoleCommandSender.class))).isEqualTo("admin:console");
    }
}
