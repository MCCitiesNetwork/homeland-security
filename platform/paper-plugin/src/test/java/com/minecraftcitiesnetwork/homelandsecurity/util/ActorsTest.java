package com.minecraftcitiesnetwork.homelandsecurity.util;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.InvestigationSolvedWantedListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveManagerImp;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import org.assertj.core.api.Assertions;


class ActorsTest {

    @Test
    @DisplayName("a player is written as their account, which a rename cannot make stale")
    void aPlayerIsWrittenAsTheirAccount() {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(Players.ALICE);

        Assertions.assertThat(Actors.identifier(player)).isEqualTo(Players.ALICE.toString());
    }

    @Test
    void whatIsWrittenReadsBackAsTheNameOrTheConsole() {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(Players.ALICE);
        String written = Actors.identifier(player);

        Assertions.assertThat(PlayerNames.displayActor(written, Map.of(written, "Alex"))).isEqualTo("Alex");
        Assertions.assertThat(PlayerNames.displayActor(Actors.identifier(Mockito.mock(ConsoleCommandSender.class))))
                .isEqualTo("Console");
    }

    @Test
    @DisplayName("the plugin's own actors are written from the api's prefix and read back as the system")
    void theSystemActorsReadBackAsTheSystem() {
        for (String actor : List.of(FugitiveManagerImp.ESCAPE_ACTOR, InvestigationSolvedWantedListener.SOLVED_ACTOR)) {
            Assertions.assertThat(actor).startsWith(PlayerNames.SYSTEM_ACTOR_PREFIX);
            Assertions.assertThat(PlayerNames.displayActor(actor)).isEqualTo("Automatic");
        }
    }

    @Test
    void theConsoleIsWrittenAsAdminConsole() {
        Assertions.assertThat(Actors.identifier(Mockito.mock(ConsoleCommandSender.class))).isEqualTo("admin:console");
    }
}
