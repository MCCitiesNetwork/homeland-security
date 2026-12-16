package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.CaseAuditor;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.ReplayCameraPermissions;
import org.assertj.core.api.Assertions;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * {@code /hs help} is a second declaration of the command tree, written by hand beside each branch.
 * This builds the real registration, every command the plugin registers in the order it registers
 * them, and holds the two to each other: every line names a command the tree runs, every command
 * the tree runs has a line, and a line is shown to exactly the senders the tree lets run it.
 */
class CommandHelpAgreesWithTreeTest {

    /**
     * Commands the tree runs that help leaves out on purpose. Each is a second spelling of a command
     * help lists, kept so that what players typed before still works.
     */
    private static final Set<String> NOT_IN_HELP = Set.of(
            // The old spelling of "track cancel".
            "track off",
            // The old spelling of "processing gps cancel".
            "processing gps off",
            // An undocumented alias of "emergency menu" from before the commands moved to Brigadier.
            "emergency open");

    /**
     * Where a root of its own lives under {@code /hs}. A root not named here is a shortcut for the
     * {@code /hs} word of the same name.
     */
    private static final Map<String, String> SHORTCUTS = Map.of(
            "911", "emergency submit",
            "cases", "emergency menu");

    private static final AtomicReference<Set<String>> HELD = new AtomicReference<>(Set.of());

    private static CommandRegistration commands;
    private static List<CommandRegistration.Root> roots;
    private static Map<String, LiteralCommandNode<CommandSourceStack>> trees;
    private static Player player;
    private static CommandSourceStack playerSource;
    private static ConsoleCommandSender console;
    private static CommandSourceStack consoleSource;

    @BeforeAll
    static void buildTheRealRegistration() {
        commands = new CommandRegistration();
        // The server provides Paper's own argument types; without one, a uuid argument is any type.
        try (MockedStatic<ArgumentTypes> types = Mockito.mockStatic(ArgumentTypes.class)) {
            types.when(ArgumentTypes::uuid).thenReturn(StringArgumentType.word());
            HomelandSecurityCommands.registerAll(commands, Plugins.mock(), Mockito.mock(CaseAuditor.class));
        }
        roots = commands.build();
        trees = roots.stream().collect(Collectors.toMap(root -> root.node().getName(), CommandRegistration.Root::node));

        player = Mockito.mock(Player.class);
        Mockito.when(player.hasPermission(Mockito.anyString()))
                .thenAnswer(invocation -> HELD.get().contains(invocation.<String>getArgument(0)));
        playerSource = sourceOf(player);

        console = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(console.hasPermission(Mockito.anyString())).thenReturn(true);
        consoleSource = sourceOf(console);
    }

    private static CommandSourceStack sourceOf(CommandSender sender) {
        CommandSourceStack source = Mockito.mock(CommandSourceStack.class);
        Mockito.when(source.getSender()).thenReturn(sender);
        return source;
    }

    private static LiteralCommandNode<CommandSourceStack> main() {
        return trees.get(CommandRegistration.MAIN);
    }

    // What a help line names

    /**
     * The paths a usage names, from the root down: {@code [x]} ends one path before it and one
     * after it, {@code <x>} is any argument, and any other word is that word.
     *
     * @return the paths, each ending at the node the line says runs; empty when the usage names a
     *         word the tree does not have
     */
    private static List<List<CommandNode<CommandSourceStack>>> pathsOf(CommandNode<CommandSourceStack> root, List<String> words) {
        List<List<CommandNode<CommandSourceStack>>> ended = new ArrayList<>();
        List<List<CommandNode<CommandSourceStack>>> open = List.of(List.of(root));
        for (String word : words) {
            if (word.startsWith("[")) {
                ended.addAll(open);
            }
            open = open.stream().flatMap(path -> stepsFrom(path, word)).toList();
        }
        ended.addAll(open);
        return ended;
    }

    private static Stream<List<CommandNode<CommandSourceStack>>> stepsFrom(List<CommandNode<CommandSourceStack>> path, String word) {
        CommandNode<CommandSourceStack> last = path.getLast();
        boolean argument = word.startsWith("<") || word.startsWith("[");
        return last.getChildren().stream()
                .filter(child -> argument ? child instanceof ArgumentCommandNode : child instanceof LiteralCommandNode && child.getName().equals(word))
                .map(child -> Stream.concat(path.stream(), Stream.of(child)).toList());
    }

    private static List<String> wordsAfterHs(CommandRegistration.HelpLine line) {
        List<String> words = Arrays.asList(line.usage().split(" "));
        Assertions.assertThat(words.getFirst()).as(line.usage()).isEqualTo("/" + CommandRegistration.SHORT);
        return words.subList(1, words.size());
    }

    private static List<List<CommandNode<CommandSourceStack>>> pathsOf(CommandRegistration.HelpLine line) {
        return pathsOf(main(), wordsAfterHs(line));
    }

    private static boolean usable(List<CommandNode<CommandSourceStack>> path, CommandSourceStack source) {
        return path.stream().allMatch(node -> node.canUse(source));
    }

    // What the tree runs

    private static void collectExecutable(
            List<CommandNode<CommandSourceStack>> path, List<List<CommandNode<CommandSourceStack>>> into) {
        if (path.getLast().getCommand() != null) {
            into.add(path);
        }
        path.getLast().getChildren().forEach(child -> collectExecutable(
                Stream.concat(path.stream(), Stream.of(child)).toList(), into));
    }

    private static List<List<CommandNode<CommandSourceStack>>> executablePaths(CommandNode<CommandSourceStack> root) {
        List<List<CommandNode<CommandSourceStack>>> paths = new ArrayList<>();
        collectExecutable(List.of(root), paths);
        return paths;
    }

    /** A path as it is typed after its root, an argument written {@code <>}. */
    private static String typed(List<CommandNode<CommandSourceStack>> path) {
        return path.stream().skip(1)
                .map(node -> node instanceof ArgumentCommandNode ? "<>" : node.getName())
                .collect(Collectors.joining(" "));
    }

    // Who is asking

    /** No permission, each permission on its own, and every two of them together. */
    private static List<Set<String>> permissionProfiles() {
        List<String> nodes = Stream.concat(
                        Arrays.stream(HomelandSecurityPermission.values()).map(HomelandSecurityPermission::permission),
                        Stream.of(ReplayCameraPermissions.FREECAM, ReplayCameraPermissions.SPECTATE))
                .distinct()
                .toList();
        List<Set<String>> profiles = new ArrayList<>();
        profiles.add(Set.of());
        nodes.forEach(node -> profiles.add(Set.of(node)));
        IntStream.range(0, nodes.size()).forEach(first -> profiles.addAll(pairsWith(nodes, first)));
        return profiles;
    }

    /** The node at {@code first} with each node after it. */
    private static List<Set<String>> pairsWith(List<String> nodes, int first) {
        return nodes.subList(first + 1, nodes.size()).stream().map(second -> Set.of(nodes.get(first), second)).toList();
    }

    @Test
    @DisplayName("every help line names a command the tree runs")
    void everyHelpLineNamesACommandTheTreeRuns() {
        commands.helpLines().forEach(line -> {
            List<List<CommandNode<CommandSourceStack>>> paths = pathsOf(line);
            Assertions.assertThat(paths).as("%s names words the tree does not have", line.usage()).isNotEmpty();
            Assertions.assertThat(paths).as("%s names a word that runs nothing", line.usage())
                    .allSatisfy(path -> Assertions.assertThat(path.getLast().getCommand()).isNotNull());
        });
    }

    @Test
    @DisplayName("every command the tree runs has a help line, but for the spellings left out on purpose")
    void everyCommandTheTreeRunsHasAHelpLine() {
        Set<CommandNode<CommandSourceStack>> described = commands.helpLines().stream()
                .flatMap(line -> pathsOf(line).stream())
                .map(List::getLast)
                .collect(Collectors.toSet());

        List<String> undescribed = executablePaths(main()).stream()
                .filter(path -> !described.contains(path.getLast()))
                .map(CommandHelpAgreesWithTreeTest::typed)
                .toList();

        Assertions.assertThat(undescribed).containsExactlyInAnyOrderElementsOf(NOT_IN_HELP);
    }

    @Test
    @DisplayName("a help line is shown to exactly the players the tree lets run it")
    void aLineIsShownToWhoeverTheTreeLetsRunIt() {
        Map<CommandRegistration.HelpLine, List<List<CommandNode<CommandSourceStack>>>> paths = commands.helpLines().stream()
                .collect(Collectors.toMap(Function.identity(), CommandHelpAgreesWithTreeTest::pathsOf));
        List<String> disagreements = permissionProfiles().stream()
                .flatMap(held -> helpAgainstTree(paths, held))
                .toList();
        Assertions.assertThat(disagreements).isEmpty();
    }

    /** Each line whose help says otherwise than its tree, for a player holding {@code held}. */
    private static Stream<String> helpAgainstTree(
            Map<CommandRegistration.HelpLine, List<List<CommandNode<CommandSourceStack>>>> paths, Set<String> held) {
        HELD.set(held);
        return paths.entrySet().stream()
                .filter(entry -> entry.getKey().isShownTo(player) != entry.getValue().stream().anyMatch(path -> usable(path, playerSource)))
                .map(entry -> entry.getKey().usage() + " holding " + held + ": help " + entry.getKey().isShownTo(player))
                .toList()
                .stream();
    }

    @Test
    @DisplayName("the console is shown every command but those only a player can use")
    void theConsoleIsShownEveryCommandButThoseOnlyAPlayerCanUse() {
        List<CommandRegistration.HelpLine> lines = commands.helpLines();
        Assertions.assertThat(lines).allSatisfy(line -> Assertions.assertThat(pathsOf(line))
                .as("%s runs for the console", line.usage())
                .anyMatch(path -> usable(path, consoleSource)));

        Assertions.assertThat(commands.helpLinesFor(console))
                .extracting(CommandRegistration.HelpLine::usage)
                .containsExactlyElementsOf(lines.stream().filter(line -> !line.playersOnly()).map(CommandRegistration.HelpLine::usage).toList())
                .contains("/hs help", "/hs reload", "/hs bail [player]", "/hs admin wanted <player> clear")
                .doesNotContain("/hs me", "/hs replay stop", "/hs duel end", "/hs admin audit apply");
    }

    @Test
    @DisplayName("a root of its own runs what its /hs word runs, for the same senders")
    void aRootOfItsOwnRunsWhatItsHsWordRuns() {
        List<String> disagreements = trees.values().stream()
                .filter(root -> !root.getName().equals(CommandRegistration.MAIN))
                .flatMap(root -> executablePaths(root).stream().flatMap(path -> shortcutAgainstHs(root, path)))
                .toList();
        Assertions.assertThat(disagreements).isEmpty();
    }

    /** How a command under a root of its own differs from the same command under {@code /hs}. */
    private static Stream<String> shortcutAgainstHs(LiteralCommandNode<CommandSourceStack> root, List<CommandNode<CommandSourceStack>> path) {
        List<String> under = Arrays.asList(SHORTCUTS.getOrDefault(root.getName(), root.getName()).split(" "));
        List<String> words = Stream.concat(under.stream(), path.stream().skip(1)
                .map(node -> node instanceof ArgumentCommandNode ? "<x>" : node.getName())).toList();
        List<List<CommandNode<CommandSourceStack>>> twins = pathsOf(main(), words).stream()
                .filter(twin -> twin.getLast().getCommand() != null)
                .toList();
        String shortcut = "/" + root.getName() + " " + typed(path);
        if (twins.isEmpty()) {
            return Stream.of(shortcut + " runs nothing under /hs " + String.join(" ", words));
        }
        return permissionProfiles().stream()
                .filter(held -> {
                    HELD.set(held);
                    return usable(path, playerSource) != twins.stream().anyMatch(twin -> usable(twin, playerSource));
                })
                .map(held -> shortcut + " holding " + held)
                .toList()
                .stream();
    }

    @Test
    @DisplayName("every root is handed to Paper with a description")
    void everyRootHasADescription() {
        Assertions.assertThat(roots).extracting(CommandRegistration.Root::description).allSatisfy(
                description -> Assertions.assertThat(description).isNotBlank());
        Assertions.assertThat(trees.keySet()).contains("911", "cases", "consent", "debt", "duel", "wanted");
    }
}
