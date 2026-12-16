package com.minecraftcitiesnetwork.homelandsecurity.api.profile;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** How a stored actor reads to a player: the audit trail's own prefix is not shown. */
class PlayerNamesActorTest {

    @Test
    @DisplayName("a staff member stored as player:<name> is shown by name")
    void aStoredPlayerIsShownByName() {
        Assertions.assertThat(PlayerNames.displayActor("player:Steve")).isEqualTo("Steve");
    }

    @Test
    @DisplayName("the console and the plugin's own actors are shown as config.yml calls them")
    void theConsoleAndTheSystemAreNamed() {
        PlayerNames.configureActors("The console", "By itself");
        try {
            Assertions.assertThat(PlayerNames.displayActor("admin:console")).isEqualTo("The console");
            Assertions.assertThat(PlayerNames.displayActor("system:fugitive")).isEqualTo("By itself");
            Assertions.assertThat(PlayerNames.displayActor("system:case-solved")).isEqualTo("By itself");
        } finally {
            PlayerNames.configureActors("", "");
        }
        Assertions.assertThat(PlayerNames.displayActor("admin:console")).isEqualTo("Console");
        Assertions.assertThat(PlayerNames.displayActor("system:expiry")).isEqualTo("Automatic");
    }

    @Test
    @DisplayName("a known kind with nothing usable after it is the unknown name, not the stored form")
    void aKnownKindWithNoNameIsUnknown() {
        Assertions.assertThat(PlayerNames.displayActor("player:")).isEqualTo(PlayerNames.unknownName());
        Assertions.assertThat(PlayerNames.displayActor("player:   ")).isEqualTo(PlayerNames.unknownName());
        Assertions.assertThat(PlayerNames.displayActor("admin:")).isEqualTo(PlayerNames.unknownName());
    }

    @Test
    @DisplayName("an admin actor other than the console is shown by what follows the kind")
    void anotherAdminActorIsShownWithoutItsKind() {
        Assertions.assertThat(PlayerNames.displayActor("admin:Dispatch")).isEqualTo("Dispatch");
    }

    @Test
    @DisplayName("any other stored text is shown as stored")
    void otherTextIsShownAsStored() {
        Assertions.assertThat(PlayerNames.displayActor("Detective Division")).isEqualTo("Detective Division");
    }

    @Test
    @DisplayName("a name already looked up wins")
    void aResolvedNameWins() {
        Assertions.assertThat(PlayerNames.displayActor("player:Steve", "Alex")).isEqualTo("Alex");
    }
}
