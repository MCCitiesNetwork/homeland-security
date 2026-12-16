package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardContents;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseFind;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayAccess;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * An investigation as a command argument: what resolves it from what a player typed, and which
 * ones they are offered. One object answers both, so what completes is what resolves.
 *
 * <h2>Resolution order</h2>
 * A full UUID first, then a case reference, then a title. A reference is what completion offers, so
 * it is tried before titles. Ambiguity resolves to nothing rather than to whichever case iterates
 * first: a short reference prefix matching two cases is read as a title instead, as the case board's
 * find box reads it as a name, and is no match when no title is; an exact title always beats a partial
 * one, so "Steve Murder" does not silently pick "Steve Murder #2".
 * <p>
 * The argument is a string the server parses, quotes allowed, and the case is looked up when the
 * command runs: Brigadier parses an argument without knowing who typed it, and which cases
 * resolve depends on who is asking.
 */
public final class InvestigationArgument {

    /** The most case references offered at once; a list longer than this is no help to read. */
    private static final int MAX_SUGGESTIONS = 50;

    /** Every case, for an argument that holds none back. */
    private static final @NotNull BiPredicate<CommandSender, Investigation<?, ?>> EVERY_CASE = (_, _) -> true;

    private final @NotNull CommandHost plugin;

    /** Which cases a sender may see. */
    private final @NotNull BiPredicate<CommandSender, Investigation<?, ?>> visibleIf;

    /** Which cases a sender is offered. */
    private final @NotNull BiPredicate<CommandSender, Investigation<?, ?>> suggestedIf;

    private InvestigationArgument(
            @NotNull CommandHost plugin,
            @NotNull BiPredicate<CommandSender, Investigation<?, ?>> visibleIf,
            @NotNull BiPredicate<CommandSender, Investigation<?, ?>> suggestedIf
    ) {
        this.plugin = plugin;
        this.visibleIf = visibleIf;
        this.suggestedIf = suggestedIf;
    }

    /** Any investigation the server knows. For staff commands. */
    public static @NotNull InvestigationArgument any(@NotNull CommandHost plugin) {
        return new InvestigationArgument(plugin, EVERY_CASE, EVERY_CASE);
    }

    /**
     * Any investigation the server knows, so the command can say why one will not open, but a player
     * is offered only the cases their case board would let them open - see
     * {@code CaseBoardContents.opensFor}. The console is offered every case.
     */
    public static @NotNull InvestigationArgument onBoard(@NotNull CommandHost plugin) {
        return new InvestigationArgument(plugin, EVERY_CASE, InvestigationArgument::onBoard);
    }

    /**
     * Only the cases the sender is a detective on, unless they hold the override permission.
     * Suggestions are filtered the same way, so a case they may not see is never offered - a
     * completion list is a disclosure like any other.
     */
    public static @NotNull InvestigationArgument own(@NotNull CommandHost plugin) {
        return new InvestigationArgument(plugin, InvestigationArgument::isOwnCase, InvestigationArgument::isOwnCase);
    }

    /**
     * Only the cases the sender may watch the replay of - see {@link ReplayAccess}. Suggestions are
     * filtered the same way, so the list of cases is not itself a way to learn about other people's.
     */
    public static @NotNull InvestigationArgument replayable(@NotNull CommandHost plugin) {
        return new InvestigationArgument(plugin, ReplayAccess::mayWatch, ReplayAccess::mayWatch);
    }

    private static boolean onBoard(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return !(sender instanceof Player player) || CaseBoardContents.opensFor(player, investigation);
    }

    private static boolean isOwnCase(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(sender)
                || (sender instanceof Player player && investigation.isDetective(player.getUniqueId()));
    }

    /** The argument node, named {@code name}, completing with the cases the sender is offered. */
    public @NotNull RequiredArgumentBuilder<CommandSourceStack, String> node(@NotNull String name) {
        return Commands.argument(name, type()).suggests(suggestions());
    }

    /** A string, quotes allowed: a title has spaces. */
    public @NotNull ArgumentType<String> type() {
        return StringArgumentType.string();
    }

    /**
     * The case the argument {@code name} names for whoever ran the command. When it names none,
     * they are told so and get nothing.
     */
    public @NotNull Optional<Investigation<?, ?>> resolveOrTell(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        CommandSender sender = context.getSource().getSender();
        String typed = StringArgumentType.getString(context, name).trim();
        Optional<Investigation<?, ?>> found = resolve(sender, typed);
        if (found.isEmpty()) {
            Messages.send(sender, MessageKeys.INVESTIGATION_NO_MATCH, Messages.value("input", typed));
        }
        return found;
    }

    private @NotNull Optional<Investigation<?, ?>> resolve(@NotNull CommandSender sender, @NotNull String typed) {
        Optional<UUID> id = uuidOf(typed);
        if (id.isPresent()) {
            return byId(id.orElseThrow()).filter(investigation -> visible(sender, investigation));
        }

        Collection<Investigation<?, ?>> all = allCases();
        List<Investigation<?, ?>> byReference = CaseFind.byReference(all, Investigation::uniqueIdentifier, typed)
                .stream()
                .filter(investigation -> visible(sender, investigation))
                .toList();
        if (byReference.size() == 1) {
            return Optional.of(byReference.getFirst());
        }

        String lowered = typed.toLowerCase(Locale.ROOT);
        List<Investigation<?, ?>> fuzzy = new ArrayList<>();
        for (Investigation<?, ?> investigation : all) {
            String title = InvestigationTitles.display(investigation.title());
            boolean exact = title.equalsIgnoreCase(typed);
            if (!exact && !title.toLowerCase(Locale.ROOT).contains(lowered)) {
                continue;
            }
            if (!visible(sender, investigation)) {
                continue;
            }
            if (exact) {
                return Optional.of(investigation);
            }
            fuzzy.add(investigation);
        }
        return fuzzy.size() == 1 ? Optional.of(fuzzy.getFirst()) : Optional.empty();
    }

    private static @NotNull Optional<UUID> uuidOf(@NotNull String typed) {
        try {
            return Optional.of(UUID.fromString(typed));
        } catch (IllegalArgumentException notAUuid) {
            return Optional.empty();
        }
    }

    private boolean visible(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return visibleIf.test(sender, investigation);
    }

    /**
     * The case with this id, or empty. Investigations load after the commands register; until then
     * nothing is found, rather than an internal error surfacing where a "still starting up" answer
     * belongs. {@link #allCases} reads the same way.
     */
    private @NotNull Optional<Investigation<?, ?>> byId(@NotNull UUID id) {
        try {
            return plugin.investigationManager().getInvestigation(id);
        } catch (RuntimeException notReady) {
            return Optional.empty();
        }
    }

    private @NotNull Collection<Investigation<?, ?>> allCases() {
        try {
            return plugin.investigationManager().investigations();
        } catch (RuntimeException notReady) {
            return List.of();
        }
    }

    /**
     * The references of the cases the sender is offered that start with what is typed so far, at most
     * {@link #MAX_SUGGESTIONS}. Whether the sender is offered the case is asked only for a case whose
     * reference passes, since it is far dearer.
     */
    public @NotNull SuggestionProvider<CommandSourceStack> suggestions() {
        return CommandSuggestions.of((sender, partial) -> {
            List<String> references = new ArrayList<>();
            for (Investigation<?, ?> investigation : allCases()) {
                // The reference is the token worth offering: it is short, unique and stable, where a
                // title has spaces and changes with the victim's name.
                String reference = CaseReference.of(investigation.uniqueIdentifier());
                if (reference.toLowerCase(Locale.ROOT).startsWith(partial) && suggested(sender, investigation)) {
                    references.add(reference);
                    if (references.size() == MAX_SUGGESTIONS) {
                        break;
                    }
                }
            }
            return references;
        });
    }

    private boolean suggested(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return suggestedIf.test(sender, investigation);
    }
}
