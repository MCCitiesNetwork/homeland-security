package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Where every command class puts its commands, and the line {@code /hs help} prints for each.
 * <p>
 * One root, {@code /homelandsecurity} with its alias {@code /hs}, carries almost everything, and
 * some forty classes each add a word or two under it. Brigadier merges two branches that start
 * with the same word, so each class adds its own branch to {@link #hs()} and none has to know
 * about the others. The admin commands share one more word, {@link #admin()}. A few commands also
 * answer to a name of their own, such as {@code /cases}: {@link #root(String, String)} is that
 * name's tree.
 * <p>
 * Brigadier's merge keeps the requirement of the branch added first and drops the requirement of
 * any later one, silently. So the trees here refuse a merge that would drop one: two branches that
 * start with the same word must give it the same requirement, which in practice means none. Same
 * means the same predicate instance, since two predicates cannot be compared for what they let
 * through: two classes that put one gate on a shared word share one gate constant.
 * <p>
 * Brigadier keeps no description of a command and writes an optional argument as two paths, so
 * the help line is said here, beside the branch it describes: its usage as a player types it, what
 * it does, and who may see it.
 */
public final class CommandRegistration {

    /** The plugin's main command. */
    public static final @NotNull String MAIN = "homelandsecurity";

    /** What players type for {@link #MAIN}, and what help is written in. */
    public static final @NotNull String SHORT = "hs";

    /** What the server's own {@code /help} says of {@link #MAIN}. */
    private static final @NotNull String MAIN_DESCRIPTION = "Police, cases, jail and records";

    /** The word in front of every admin command. */
    private static final @NotNull String ADMIN = "admin";

    /**
     * One line of {@code /hs help}.
     *
     * @param usage             the command as typed, arguments included: {@code /hs tool <namespace> <key>}
     * @param description       what it does
     * @param visibleTo         who is shown the line: whoever may run the command
     * @param permissionDisplay the node or nodes it needs, or {@code none}
     * @param playersOnly       whether only a player can use it, so the console is not shown it
     */
    public record HelpLine(
            @NotNull String usage,
            @NotNull String description,
            @NotNull Predicate<CommandSender> visibleTo,
            @NotNull String permissionDisplay,
            boolean playersOnly
    ) {

        /** Whether {@code sender} is shown this line. */
        public boolean isShownTo(@NotNull CommandSender sender) {
            return visibleTo.test(sender) && (!playersOnly || sender instanceof Player);
        }
    }

    /** A help line just added, which can still be marked. */
    public final class AddedLine {

        private final int index;

        private AddedLine(int index) {
            this.index = index;
        }

        /**
         * Marks the line as a command only a player can use: its handler tells any other sender so.
         * The console holds every permission, and is not shown it.
         */
        public void playersOnly() {
            HelpLine line = help.get(index);
            help.set(index, new HelpLine(line.usage(), line.description(), line.visibleTo(), line.permissionDisplay(), true));
        }
    }

    /**
     * A root command as it is handed to Paper.
     *
     * @param node        the tree, built
     * @param description what the server's own {@code /help} says of it
     * @param aliases     the other names it answers to
     */
    public record Root(
            @NotNull LiteralCommandNode<CommandSourceStack> node,
            @NotNull String description,
            @NotNull List<String> aliases
    ) {
    }

    private final @NotNull Map<String, MergeCheckedLiteral> roots = new LinkedHashMap<>();
    private final @NotNull Map<String, String> descriptions = new LinkedHashMap<>();
    private final @NotNull MergeCheckedLiteral admin = new MergeCheckedLiteral(ADMIN);
    private final @NotNull List<HelpLine> help = new ArrayList<>();
    private boolean built;

    public CommandRegistration() {
        declare(MAIN, MAIN_DESCRIPTION);
    }

    /** The tree of {@code /homelandsecurity}. Add a branch with {@code hs().then(...)}. */
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> hs() {
        return Objects.requireNonNull(roots.get(MAIN), "The main root is declared in the constructor.");
    }

    /**
     * The word {@code admin} under {@link #hs()}, one builder for every admin command. Add a branch
     * with {@code admin().then(...)}, never with a second {@code literal("admin")}: it is added to
     * the tree once, when the tree is built.
     */
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> admin() {
        return admin;
    }

    /**
     * The tree of a command with a name of its own, such as {@code cases}.
     *
     * @param description what the server's own {@code /help} says of it; every class that adds to
     *                    the same name gives the same one
     */
    public @NotNull LiteralArgumentBuilder<CommandSourceStack> root(@NotNull String label, @NotNull String description) {
        return declare(label, description);
    }

    private @NotNull MergeCheckedLiteral declare(@NotNull String label, @NotNull String description) {
        String declared = descriptions.putIfAbsent(label, description);
        if (declared != null && !declared.equals(description)) {
            throw new IllegalStateException("/" + label + " is described twice: '" + declared + "' and '" + description + "'.");
        }
        return roots.computeIfAbsent(label, MergeCheckedLiteral::new);
    }

    /** A help line for a command anybody may run. */
    public @NotNull AddedLine help(@NotNull String usage, @NotNull String description) {
        return add(new HelpLine(usage, description, sender -> true, "none", false));
    }

    /** A help line for a command that needs any one of {@code permissions}. */
    public @NotNull AddedLine help(@NotNull String usage, @NotNull String description, HomelandSecurityPermission @NotNull ... permissions) {
        return help(usage, description, List.of(permissions));
    }

    /** {@link #help(String, String, HomelandSecurityPermission...)}, for a rule held as a list. */
    public @NotNull AddedLine help(@NotNull String usage, @NotNull String description, @NotNull Collection<HomelandSecurityPermission> permissions) {
        List<HomelandSecurityPermission> any = List.copyOf(permissions);
        return add(new HelpLine(usage, description,
                sender -> any.stream().anyMatch(permission -> permission.has(sender)),
                any.stream().map(HomelandSecurityPermission::permission).collect(Collectors.joining(" | ")),
                false));
    }

    /** A help line for a command that needs every one of {@code permissions}. */
    public @NotNull AddedLine helpAllOf(@NotNull String usage, @NotNull String description, HomelandSecurityPermission @NotNull ... permissions) {
        return helpAllOf(usage, description, List.of(permissions));
    }

    /** {@link #helpAllOf(String, String, HomelandSecurityPermission...)}, for a rule held as a list. */
    public @NotNull AddedLine helpAllOf(@NotNull String usage, @NotNull String description, @NotNull Collection<HomelandSecurityPermission> permissions) {
        List<HomelandSecurityPermission> all = List.copyOf(permissions);
        return add(new HelpLine(usage, description,
                sender -> all.stream().allMatch(permission -> permission.has(sender)),
                all.stream().map(HomelandSecurityPermission::permission).collect(Collectors.joining(" & ")),
                false));
    }

    /**
     * A help line for a command whose gate is not a list of this plugin's permissions.
     *
     * @param visibleTo         whoever the command would let through
     * @param permissionDisplay what it needs, as the help prints it
     */
    public @NotNull AddedLine help(@NotNull String usage, @NotNull String description,
                                   @NotNull Predicate<CommandSender> visibleTo, @NotNull String permissionDisplay) {
        return add(new HelpLine(usage, description, visibleTo, permissionDisplay, false));
    }

    private @NotNull AddedLine add(@NotNull HelpLine line) {
        help.add(line);
        return new AddedLine(help.size() - 1);
    }

    /** Every help line, in the order help prints them. */
    public @NotNull List<HelpLine> helpLines() {
        return help.stream().sorted((a, b) -> a.usage().compareTo(b.usage())).toList();
    }

    /** The help lines {@code sender} is shown, in the order help prints them. */
    public @NotNull List<HelpLine> helpLinesFor(@NotNull CommandSender sender) {
        return helpLines().stream().filter(line -> line.isShownTo(sender)).toList();
    }

    /**
     * Every tree, built, with a word hidden from whoever may run nothing under it.
     *
     * @throws IllegalStateException when called a second time, when a class put {@code admin} under
     *                               {@link #hs()} itself, or when two branches gave one word
     *                               requirements that are not the same predicate
     */
    public @NotNull List<Root> build() {
        if (built) {
            throw new IllegalStateException("The commands are built twice; build them once and register what the first build gave.");
        }
        built = true;
        MergeCheckedLiteral main = roots.get(MAIN);
        if (main != null && !admin.getArguments().isEmpty()) {
            if (main.getArguments().stream().anyMatch(child -> child.getName().equals(ADMIN))) {
                throw new IllegalStateException("/hs admin was added without CommandRegistration.admin(); add every admin command through it.");
            }
            main.then(admin);
        }
        List<Root> trees = new ArrayList<>();
        roots.forEach((label, builder) -> trees.add(new Root(
                CommandTrees.hideUnusable(builder.build()),
                Objects.requireNonNull(descriptions.get(label), "Every root is declared with a description."),
                label.equals(MAIN) ? List.of(SHORT) : List.of())));
        return trees;
    }

    /**
     * A word whose branches are merged by Brigadier, refusing a merge that would drop a requirement.
     * Brigadier copies the command of a later branch onto the word it merges into, and its children,
     * but never its requirement. Requirements are compared as instances: equal gates built twice are
     * refused, so a gate two branches share is one constant. Un-gated branches compare equal because
     * Brigadier's default requirement is a non-capturing lambda, which is one shared instance;
     * {@code CommandRegistrationTest} fails first if that ever stops being true.
     */
    private static final class MergeCheckedLiteral extends LiteralArgumentBuilder<CommandSourceStack> {

        private MergeCheckedLiteral(@NotNull String literal) {
            super(literal);
        }

        @Override
        public @NotNull LiteralArgumentBuilder<CommandSourceStack> then(@NotNull ArgumentBuilder<CommandSourceStack, ?> argument) {
            return then(argument.build());
        }

        @Override
        public @NotNull LiteralArgumentBuilder<CommandSourceStack> then(@NotNull CommandNode<CommandSourceStack> argument) {
            refuseLostRequirement(getArguments(), argument, getLiteral());
            return super.then(argument);
        }

        /**
         * Throws when {@code incoming} would be merged into a word already among {@code siblings}
         * whose requirement differs, at that word or at any word under it.
         */
        private static void refuseLostRequirement(
                @NotNull Collection<CommandNode<CommandSourceStack>> siblings,
                @NotNull CommandNode<CommandSourceStack> incoming,
                @NotNull String path) {
            String here = path + " " + incoming.getName();
            siblings.stream().filter(sibling -> sibling.getName().equals(incoming.getName())).findFirst().ifPresent(existing -> {
                if (existing.getRequirement() != incoming.getRequirement()) {
                    throw new IllegalStateException("/" + here + " is added twice, and not with the same requirement. Brigadier would"
                            + " keep the first and drop the other: share one gate constant, or put the requirement on a word only one"
                            + " command has.");
                }
                incoming.getChildren().forEach(child -> refuseLostRequirement(existing.getChildren(), child, here));
            });
        }
    }
}
