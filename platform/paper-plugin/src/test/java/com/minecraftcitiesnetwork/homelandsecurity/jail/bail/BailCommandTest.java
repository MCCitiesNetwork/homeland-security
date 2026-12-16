package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/** Whose bail {@code /hs bail <player>} asks for is decided by the account the name resolved to. */
class BailCommandTest {

    private static final UUID SELF = UUID.fromString("0f6a8f1e-5d47-4b8a-9c3e-2a1b7c9d4e01");
    private static final UUID OTHER = UUID.fromString("7c2e9b40-1a3d-4f6e-8b5c-9d0a1e2f3b77");

    private static Player playerHolding(HomelandSecurityPermission... held) {
        Set<String> nodes = Set.of(Arrays.stream(held).map(HomelandSecurityPermission::permission).toArray(String[]::new));
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(SELF);
        Mockito.when(player.getName()).thenReturn("Prisoner_One");
        Mockito.when(player.hasPermission(Mockito.anyString())).thenAnswer(invocation -> nodes.contains(invocation.<String>getArgument(0)));
        return player;
    }

    @Test
    @DisplayName("a prisoner who names themselves pays their own bail with only the self permission")
    void namingYourselfIsYourOwnBail() {
        Player prisoner = playerHolding(HomelandSecurityPermission.JAIL_BAIL_SELF);

        Assertions.assertThat(BailCommand.refusal(prisoner, SELF)).isEmpty();
    }

    @Test
    @DisplayName("somebody else's bail needs the wider permission, and says so")
    void somebodyElsesBailNeedsTheWiderPermission() {
        Player prisoner = playerHolding(HomelandSecurityPermission.JAIL_BAIL_SELF);

        Assertions.assertThat(BailCommand.refusal(prisoner, OTHER)).isEqualTo(Optional.of(MessageKeys.BAIL_OTHERS_NO_PERMISSION));
        Assertions.assertThat(BailCommand.refusal(playerHolding(HomelandSecurityPermission.JAIL_BAIL), OTHER)).isEmpty();
    }

    @Test
    @DisplayName("a player with neither permission is refused their own bail with the line for their own")
    void neitherPermissionIsRefusedAsTheirOwn() {
        Assertions.assertThat(BailCommand.refusal(playerHolding(), SELF)).isEqualTo(Optional.of(MessageKeys.BAIL_OWN_NO_PERMISSION));
    }

    @Test
    @DisplayName("the console names somebody else, always")
    void theConsoleNamesSomebodyElse() {
        ConsoleCommandSender console = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(console.hasPermission(Mockito.anyString())).thenReturn(true);

        Assertions.assertThat(BailCommand.refusal(console, SELF)).isEmpty();
    }

    @Test
    @DisplayName("a sender who may pay only their own bail is refused another name before it is looked up")
    void anotherNameIsRefusedWithoutALookup() {
        Player prisoner = playerHolding(HomelandSecurityPermission.JAIL_BAIL_SELF);

        Assertions.assertThat(BailCommand.refusedBeforeLookup(prisoner, "Somebody_Else")).isTrue();
        Assertions.assertThat(BailCommand.refusedBeforeLookup(prisoner, OTHER.toString())).isTrue();
    }

    @Test
    @DisplayName("their own name, in any case, or their own id, is looked up and judged as their own bail")
    void theirOwnNameIsLookedUpAndJudgedAsTheirOwn() {
        Player prisoner = playerHolding(HomelandSecurityPermission.JAIL_BAIL_SELF);

        Assertions.assertThat(BailCommand.refusedBeforeLookup(prisoner, "pRISONER_one")).isFalse();
        Assertions.assertThat(BailCommand.refusedBeforeLookup(prisoner, SELF.toString().toUpperCase(Locale.ROOT))).isFalse();
        Assertions.assertThat(BailCommand.refusal(prisoner, SELF)).as("resolved to their own account").isEmpty();
    }

    @Test
    @DisplayName("a sender who may pay anybody's bail has any name looked up")
    void aHolderOfTheOtherNodeHasAnyNameLookedUp() {
        Assertions.assertThat(BailCommand.refusedBeforeLookup(playerHolding(HomelandSecurityPermission.JAIL_BAIL), "Somebody_Else")).isFalse();
        ConsoleCommandSender console = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(console.hasPermission(Mockito.anyString())).thenReturn(true);
        Assertions.assertThat(BailCommand.refusedBeforeLookup(console, "Somebody_Else")).isFalse();
    }

    @Test
    @DisplayName("an old bail template that wrote %symbol%%amount% reads exactly the formatted amount")
    void anOldSymbolPlaceholderReadsAsNothing() {
        Map<String, String> bound = BailCommand.placeholders("Steve", "Alex", 60_000L, "$1,234.50", "Jail", "Theft");

        String rendered = PlainTextComponentSerializer.plainText()
                .serialize(MiniMessageUtil.parseOrPlain("%symbol%%amount%", bound));

        Assertions.assertThat(rendered).isEqualTo("$1,234.50");
    }
}
