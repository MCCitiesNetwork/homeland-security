package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.CommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import org.assertj.core.api.Assertions;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class CommandRegistrationTest {

    private static CommandSender holding(HomelandSecurityPermission... held) {
        CommandSender sender = Mockito.mock(CommandSender.class);
        for (HomelandSecurityPermission permission : held) {
            Mockito.when(sender.hasPermission(permission.permission())).thenReturn(true);
        }
        return sender;
    }

    private static List<String> shownTo(CommandRegistration commands, CommandSender sender) {
        return commands.helpLines().stream().filter(line -> line.visibleTo().test(sender)).map(CommandRegistration.HelpLine::usage).toList();
    }

    @Test
    @DisplayName("help lists commands in the order of what is typed, whatever order they were added in")
    void helpIsSortedByUsage() {
        CommandRegistration commands = new CommandRegistration();
        commands.help("/hs track cancel", "c");
        commands.help("/hs", "a");
        commands.help("/hs bail [player]", "b");

        Assertions.assertThat(commands.helpLines()).extracting(CommandRegistration.HelpLine::usage)
                .containsExactly("/hs", "/hs bail [player]", "/hs track cancel");
    }

    @Test
    @DisplayName("a command that needs any one of several permissions is listed to a holder of one")
    void anyOfIsListedToAHolderOfOne() {
        CommandRegistration commands = new CommandRegistration();
        commands.help("/hs cases", "x", HomelandSecurityPermission.DETECTIVE, HomelandSecurityPermission.ADMIN_TOOLS);

        Assertions.assertThat(shownTo(commands, holding(HomelandSecurityPermission.DETECTIVE))).containsExactly("/hs cases");
        Assertions.assertThat(shownTo(commands, holding())).isEmpty();
    }

    @Test
    @DisplayName("a command that needs every one of several permissions is listed only to a holder of all")
    void allOfIsListedOnlyToAHolderOfAll() {
        CommandRegistration commands = new CommandRegistration();
        commands.helpAllOf("/hs admin jail <player>", "x", HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.ADMIN_JAIL);

        Assertions.assertThat(shownTo(commands, holding(HomelandSecurityPermission.ADMIN_TOOLS))).isEmpty();
        Assertions.assertThat(shownTo(commands, holding(HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.ADMIN_JAIL)))
                .containsExactly("/hs admin jail <player>");
    }

    @Test
    @DisplayName("a command with no permission is listed to anybody")
    void aCommandWithNoPermissionIsListedToAnybody() {
        CommandRegistration commands = new CommandRegistration();
        commands.help("/hs help", "x");

        Assertions.assertThat(shownTo(commands, holding())).containsExactly("/hs help");
    }

    private static final Command<CommandSourceStack> RUNS = context -> Command.SINGLE_SUCCESS;

    private static CommandSourceStack sourceOf(CommandSender sender) {
        CommandSourceStack source = Mockito.mock(CommandSourceStack.class);
        Mockito.when(source.getSender()).thenReturn(sender);
        return source;
    }

    private static CommandNode<CommandSourceStack> builtMain(CommandRegistration commands) {
        return commands.build().getFirst().node();
    }

    @Test
    @DisplayName("a command only a player can use is not listed to the console, which holds every permission")
    void aPlayersOnlyCommandIsNotListedToTheConsole() {
        CommandRegistration commands = new CommandRegistration();
        commands.help("/hs help", "x");
        commands.help("/hs me", "x", HomelandSecurityPermission.RECORD_CRIMINAL_SELF).playersOnly();
        ConsoleCommandSender console = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(console.hasPermission(Mockito.anyString())).thenReturn(true);
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.hasPermission(Mockito.anyString())).thenReturn(true);

        Assertions.assertThat(commands.helpLinesFor(console)).extracting(CommandRegistration.HelpLine::usage).containsExactly("/hs help");
        Assertions.assertThat(commands.helpLinesFor(player)).extracting(CommandRegistration.HelpLine::usage)
                .containsExactly("/hs help", "/hs me");
    }

    @Test
    @DisplayName("the admin commands share one admin word, added to /hs once")
    void theAdminCommandsShareOneWord() {
        CommandRegistration commands = new CommandRegistration();
        commands.admin().then(Commands.literal("wanted").requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS)).executes(RUNS));
        commands.admin().then(Commands.literal("audit").requires(CommandGates.anyOf(HomelandSecurityPermission.AUDIT)).executes(RUNS));

        CommandNode<CommandSourceStack> admin = builtMain(commands).getChild("admin");

        Assertions.assertThat(admin.getChildren()).extracting(CommandNode::getName).containsExactlyInAnyOrder("wanted", "audit");
        Assertions.assertThat(admin.getChild("audit").canUse(sourceOf(holding(HomelandSecurityPermission.AUDIT)))).isTrue();
        Assertions.assertThat(admin.getChild("wanted").canUse(sourceOf(holding(HomelandSecurityPermission.AUDIT))))
                .as("a requirement survives the merge").isFalse();
    }

    @Test
    @DisplayName("an admin word added past admin() is refused, since a requirement on it would be dropped")
    void anAdminWordOfItsOwnIsRefused() {
        CommandRegistration commands = new CommandRegistration();
        commands.admin().then(Commands.literal("wanted").executes(RUNS));
        commands.hs().then(Commands.literal("admin").then(Commands.literal("audit").executes(RUNS)));

        Assertions.assertThatThrownBy(commands::build).isInstanceOf(IllegalStateException.class).hasMessageContaining("admin()");
    }

    @Test
    @DisplayName("two branches that give one word different requirements are refused as they are added")
    void aMergeThatWouldDropARequirementIsRefused() {
        CommandRegistration commands = new CommandRegistration();
        commands.hs().then(Commands.literal("record").then(Commands.literal("police").executes(RUNS)));
        commands.hs().then(Commands.literal("record").then(Commands.literal("criminal").executes(RUNS)));
        commands.hs().then(Commands.literal("emergency").then(Commands.literal("list").executes(RUNS)));

        Assertions.assertThatThrownBy(() -> commands.hs().then(Commands.literal("emergency")
                        .requires(CommandGates.anyOf(HomelandSecurityPermission.DETECTIVE))
                        .then(Commands.literal("menu").executes(RUNS))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("/homelandsecurity emergency")
                .hasMessageContaining("share one gate constant");
        Assertions.assertThatCode(() -> commands.hs().then(Commands.literal("record").then(Commands.literal("police").executes(RUNS))))
                .as("a word added again with the same requirement merges").doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a requirement two branches disagree on below the shared word is refused too")
    void aDeeperMergeThatWouldDropARequirementIsRefused() {
        CommandRegistration commands = new CommandRegistration();
        commands.admin().then(Commands.literal("investigation")
                .then(Commands.literal("clues").requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS)).executes(RUNS)));

        Assertions.assertThatThrownBy(() -> commands.admin().then(Commands.literal("investigation")
                        .then(Commands.literal("clues").requires(CommandGates.anyOf(HomelandSecurityPermission.DETECTIVE)).executes(RUNS))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("/admin investigation clues");
    }

    @Test
    @DisplayName("a root of its own carries what the server's /help says of it, and keeps one description")
    void aRootCarriesOneDescription() {
        CommandRegistration commands = new CommandRegistration();
        commands.root("duel", "Challenge").executes(RUNS);
        commands.root("duel", "Challenge");

        Assertions.assertThat(commands.build()).extracting(CommandRegistration.Root::description)
                .containsExactly("Police, cases, jail and records", "Challenge");
        CommandRegistration twice = new CommandRegistration();
        twice.root("duel", "a");
        Assertions.assertThatThrownBy(() -> twice.root("duel", "b")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("a gate of every one of several permissions lets in only a holder of all of them")
    void allOfNeedsEveryPermission() {
        List<HomelandSecurityPermission> both = List.of(HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.ADMIN_JAIL);

        Assertions.assertThat(CommandGates.allOf(both).test(sourceOf(holding(HomelandSecurityPermission.ADMIN_TOOLS)))).isFalse();
        Assertions.assertThat(CommandGates.allOf(both).test(sourceOf(holding(HomelandSecurityPermission.ADMIN_TOOLS,
                HomelandSecurityPermission.ADMIN_JAIL)))).isTrue();
        Assertions.assertThat(CommandGates.anyOf(both).test(sourceOf(holding(HomelandSecurityPermission.ADMIN_JAIL)))).isTrue();
        Assertions.assertThat(CommandGates.anyOf(both).test(sourceOf(holding()))).isFalse();
    }

    @Test
    @DisplayName("the commands are built once, and a second build says so")
    void aSecondBuildSaysSo() {
        CommandRegistration commands = new CommandRegistration();
        commands.admin().then(Commands.literal("shots").executes(RUNS));
        commands.build();

        Assertions.assertThatThrownBy(commands::build).isInstanceOf(IllegalStateException.class).hasMessageContaining("built twice");
    }

    @Test
    @DisplayName("one gate constant on a shared word merges; the same gate built twice does not")
    void aSharedGateIsOneConstant() {
        CommandRegistration commands = new CommandRegistration();
        Predicate<CommandSourceStack> gate = CommandGates.anyOf(HomelandSecurityPermission.DETECTIVE);
        commands.hs().then(Commands.literal("steps").requires(gate).then(Commands.literal("on").executes(RUNS)));

        Assertions.assertThatCode(() -> commands.hs().then(Commands.literal("steps").requires(gate).then(Commands.literal("off").executes(RUNS))))
                .doesNotThrowAnyException();
        Assertions.assertThatThrownBy(() -> commands.hs().then(Commands.literal("steps")
                        .requires(CommandGates.anyOf(HomelandSecurityPermission.DETECTIVE)).then(Commands.literal("set").executes(RUNS))))
                .isInstanceOf(IllegalStateException.class);
    }
}
