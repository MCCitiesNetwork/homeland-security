package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A source here is the set of permissions it holds, so no server is needed.
 * The tree is {@code hs admin wanted} (needs "tools") and {@code hs admin audit} (needs "audit"),
 * with {@code admin} shared and carrying no requirement of its own.
 */
class CommandTreesTest {

    private static final Command<Set<String>> RUNS = context -> Command.SINGLE_SUCCESS;

    private static LiteralArgumentBuilder<Set<String>> literal(String word) {
        return LiteralArgumentBuilder.literal(word);
    }

    private static LiteralCommandNode<Set<String>> tree() {
        LiteralArgumentBuilder<Set<String>> root = literal("hs").executes(RUNS);
        root.then(literal("admin").then(literal("wanted").requires(held -> held.contains("tools")).executes(RUNS)));
        root.then(literal("admin").then(literal("audit").requires(held -> held.contains("audit")).executes(RUNS)));
        root.then(literal("help").executes(RUNS));
        return CommandTrees.hideUnusable(root.build());
    }

    private static boolean usable(CommandNode<Set<String>> node, String... permissions) {
        return node.canUse(Set.of(permissions));
    }

    @Test
    @DisplayName("a shared word is hidden from a sender who may run nothing under it")
    void aSharedWordIsHiddenWhenNothingUnderItCanBeRun() {
        CommandNode<Set<String>> admin = tree().getChild("admin");

        Assertions.assertThat(usable(admin)).isFalse();
    }

    @Test
    @DisplayName("a shared word is shown as soon as one command under it can be run")
    void aSharedWordIsShownWhenOneCommandUnderItCanBeRun() {
        CommandNode<Set<String>> admin = tree().getChild("admin");

        Assertions.assertThat(usable(admin, "audit")).isTrue();
        Assertions.assertThat(usable(admin.getChild("audit"), "audit")).isTrue();
        Assertions.assertThat(usable(admin.getChild("wanted"), "audit")).as("the other command stays its own").isFalse();
    }

    @Test
    @DisplayName("a word that runs something itself keeps the requirement it was given")
    void aWordThatRunsSomethingKeepsItsOwnRequirement() {
        LiteralCommandNode<Set<String>> root = tree();

        Assertions.assertThat(usable(root)).as("/hs opens Home for anybody").isTrue();
        Assertions.assertThat(usable(root.getChild("help"))).isTrue();
    }

    @Test
    @DisplayName("branches that start with the same word are one branch, with every command kept")
    void branchesUnderTheSameWordAreMerged() {
        CommandNode<Set<String>> admin = tree().getChild("admin");

        Assertions.assertThat(admin.getChildren()).extracting(CommandNode::getName).containsExactlyInAnyOrder("wanted", "audit");
        Assertions.assertThat(admin.getChild("wanted").getCommand()).isSameAs(RUNS);
    }
}
