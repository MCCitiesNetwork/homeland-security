package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.List;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/** Work on a built command tree. */
public final class CommandTrees {

    private CommandTrees() {
    }

    /**
     * The same tree, with every word hidden from a sender who could run nothing under it.
     * <p>
     * Several commands share a word: {@code /hs admin} is in front of eleven of them, each with a
     * permission of its own. Brigadier gives a node one requirement, and a shared word has none
     * that is right for all of them. Left without one, {@code admin} is offered by tab completion
     * to a player who may run nothing after it. So a word that runs nothing itself is usable only
     * while something under it is.
     */
    public static <S> @NotNull LiteralCommandNode<S> hideUnusable(@NotNull LiteralCommandNode<S> root) {
        return (LiteralCommandNode<S>) rebuilt(root);
    }

    private static <S> @NotNull CommandNode<S> rebuilt(@NotNull CommandNode<S> node) {
        List<CommandNode<S>> children = node.getChildren().stream().map(CommandTrees::rebuilt).toList();
        Predicate<S> own = node.getRequirement();
        boolean runsSomething = node.getCommand() != null || node.getRedirect() != null;
        Predicate<S> usable = runsSomething
                ? own
                : source -> own.test(source) && children.stream().anyMatch(child -> child.canUse(source));
        ArgumentBuilder<S, ?> builder = node.createBuilder().requires(usable);
        children.forEach(builder::then);
        return builder.build();
    }
}
