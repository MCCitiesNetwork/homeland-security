package net.democracycraft.homelandSecurity.internal.command.parser;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardContents;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseFind;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.ReplayAccess;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.context.CommandInput;
import org.incendo.cloud.parser.ArgumentParseResult;
import org.incendo.cloud.parser.ArgumentParser;
import org.incendo.cloud.parser.ParserDescriptor;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;

/**
 * Resolves an investigation from what a player typed, and suggests the ones they may see.
 * <p>
 * The old command layer answered these two questions in two places - a private {@code
 * findInvestigation} in each module that needed one, and a separate completion method that offered
 * case references. They could disagree: completion offered a reference the resolver might then read
 * as an ambiguous prefix. Declaring the argument once means what completes is what parses.
 *
 * <h2>Resolution order</h2>
 * A full UUID first, then a case reference, then a title. A reference is what completion offers, so
 * it is tried before titles. Ambiguity resolves to nothing rather than to whichever case iterates
 * first: a short reference prefix matching two cases is read as a title instead, as the case board's
 * find box reads it as a name, and is no match when no title is; an exact title always beats a partial
 * one, so "Steve Murder" does not silently pick "Steve Murder #2".
 */
public final class InvestigationParser implements ArgumentParser<Source, Investigation<?, ?>>, SuggestionProvider<Source> {

    /** {@code Investigation.class} as the parameterised type the descriptors are declared with. */
    @SuppressWarnings("unchecked")
    private static final Class<Investigation<?, ?>> INVESTIGATION_TYPE =
            (Class<Investigation<?, ?>>) (Class<?>) Investigation.class;

    /** The most case references offered at once; a list longer than this is no help to read. */
    private static final int MAX_SUGGESTIONS = 50;

    private final @NotNull HomelandSecurity plugin;
    /** Which cases a sender may see, or null for every case. */
    private final @Nullable BiPredicate<CommandSender, Investigation<?, ?>> visibleIf;
    /** Which cases a sender is offered, or null for the ones they may see. */
    private final @Nullable BiPredicate<CommandSender, Investigation<?, ?>> suggestedIf;

    private InvestigationParser(
            @NotNull HomelandSecurity plugin,
            @Nullable BiPredicate<CommandSender, Investigation<?, ?>> visibleIf,
            @Nullable BiPredicate<CommandSender, Investigation<?, ?>> suggestedIf
    ) {
        this.plugin = plugin;
        this.visibleIf = visibleIf;
        this.suggestedIf = suggestedIf;
    }

    /** Any investigation the server knows. For staff commands. */
    public static @NotNull ParserDescriptor<Source, Investigation<?, ?>> investigationParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new InvestigationParser(plugin, null, null), INVESTIGATION_TYPE);
    }

    /**
     * Any investigation the server knows, so the command can say why one will not open, but a player
     * is offered only the cases their case board would let them open - see
     * {@code CaseBoardContents.opensFor}. The console is offered every case.
     */
    public static @NotNull ParserDescriptor<Source, Investigation<?, ?>> boardInvestigationParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new InvestigationParser(plugin, null, InvestigationParser::onBoard),
                INVESTIGATION_TYPE);
    }

    private static boolean onBoard(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return !(sender instanceof Player player) || CaseBoardContents.opensFor(player, investigation);
    }

    /**
     * Only the cases the sender is a detective on, unless they hold the override permission.
     * Suggestions are filtered the same way, so a case they may not see is never offered - a
     * completion list is a disclosure like any other.
     */
    public static @NotNull ParserDescriptor<Source, Investigation<?, ?>> ownInvestigationParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new InvestigationParser(plugin, InvestigationParser::isOwnCase, null), INVESTIGATION_TYPE);
    }

    /**
     * Only the cases the sender may watch the replay of - see {@link ReplayAccess}. Suggestions are
     * filtered the same way, so the list of cases is not itself a way to learn about other people's.
     */
    public static @NotNull ParserDescriptor<Source, Investigation<?, ?>> replayableInvestigationParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new InvestigationParser(plugin, ReplayAccess::mayWatch, null), INVESTIGATION_TYPE);
    }

    private static boolean isOwnCase(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(sender)
                || (sender instanceof Player player && investigation.isDetective(player.getUniqueId()));
    }

    @Override
    public @NotNull ArgumentParseResult<Investigation<?, ?>> parse(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        // Quotes are tolerated because a completion offering a title may be pasted back quoted.
        String typed = input.readString().replace("\"", "").trim();

        Investigation<?, ?> found = resolve(context.sender().source(), typed);
        if (found == null) {
            return ArgumentParseResult.failure(new IllegalArgumentException(
                    "No investigation matches '" + typed + "'."));
        }
        return ArgumentParseResult.success(found);
    }

    private @Nullable Investigation<?, ?> resolve(@NotNull CommandSender sender, @NotNull String typed) {
        UUID id = uuidOrNull(typed);
        if (id != null) {
            Investigation<?, ?> investigation = byId(id);
            return investigation != null && visible(sender, investigation) ? investigation : null;
        }

        Collection<Investigation<?, ?>> all = allCases();
        List<Investigation<?, ?>> byReference = CaseFind.byReference(all, Investigation::getUniqueIdentifier, typed)
                .stream()
                .filter(investigation -> visible(sender, investigation))
                .toList();
        if (byReference.size() == 1) {
            return byReference.getFirst();
        }

        String lowered = typed.toLowerCase(Locale.ROOT);
        List<Investigation<?, ?>> fuzzy = new ArrayList<>();
        for (Investigation<?, ?> investigation : all) {
            String title = InvestigationTitles.display(investigation.getTitle());
            boolean exact = title.equalsIgnoreCase(typed);
            if (!exact && !title.toLowerCase(Locale.ROOT).contains(lowered)) {
                continue;
            }
            if (!visible(sender, investigation)) {
                continue;
            }
            if (exact) {
                return investigation;
            }
            fuzzy.add(investigation);
        }
        return fuzzy.size() == 1 ? fuzzy.getFirst() : null;
    }

    private static @Nullable UUID uuidOrNull(@NotNull String typed) {
        try {
            return UUID.fromString(typed);
        } catch (IllegalArgumentException notAUuid) {
            return null;
        }
    }

    private boolean visible(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return visibleIf == null || visibleIf.test(sender, investigation);
    }

    /**
     * The case with this id, or null. Investigations load after the commands register; until then
     * nothing is found, rather than an internal error surfacing where a "still starting up" answer
     * belongs. {@link #allCases} reads the same way.
     */
    private @Nullable Investigation<?, ?> byId(@NotNull UUID id) {
        try {
            return plugin.getInvestigationManager().getInvestigation(id);
        } catch (RuntimeException notReady) {
            return null;
        }
    }

    private @NotNull Collection<Investigation<?, ?>> allCases() {
        try {
            return plugin.getInvestigationManager().getInvestigations();
        } catch (RuntimeException notReady) {
            return List.of();
        }
    }

    /**
     * The references of the cases the sender is offered that start with what is typed so far, at most
     * {@link #MAX_SUGGESTIONS}. Whether the sender is offered the case is asked only for a case whose
     * reference passes, since it is far dearer.
     */
    @Override
    public @NotNull CompletableFuture<? extends Iterable<? extends Suggestion>> suggestionsFuture(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        String partial = input.peekString();
        CommandSender sender = context.sender().source();
        List<Suggestion> suggestions = new ArrayList<>();
        for (Investigation<?, ?> investigation : allCases()) {
            // The reference is the token worth offering: it is short, unique and stable, where a
            // title has spaces and changes with the victim's name.
            String reference = CaseReference.of(investigation.getUniqueIdentifier());
            if (reference.regionMatches(true, 0, partial, 0, partial.length()) && suggested(sender, investigation)) {
                suggestions.add(Suggestion.suggestion(reference));
                if (suggestions.size() == MAX_SUGGESTIONS) {
                    break;
                }
            }
        }
        return CompletableFuture.completedFuture(suggestions);
    }

    private boolean suggested(@NotNull CommandSender sender, @NotNull Investigation<?, ?> investigation) {
        return suggestedIf == null ? visible(sender, investigation) : suggestedIf.test(sender, investigation);
    }
}
