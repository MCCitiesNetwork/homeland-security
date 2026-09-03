package net.democracycraft.homelandSecurity.internal.command.parser;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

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
 * first: a short reference prefix matching two cases is not a match, and an exact title always
 * beats a partial one, so "Steve Murder" does not silently pick "Steve Murder #2".
 */
public final class InvestigationParser implements ArgumentParser<Source, Investigation<?, ?>>, SuggestionProvider<Source> {

    private final @NotNull HomelandSecurity plugin;
    private final boolean ownCasesOnly;
    private final boolean greedy;

    private InvestigationParser(@NotNull HomelandSecurity plugin, boolean ownCasesOnly, boolean greedy) {
        this.plugin = plugin;
        this.ownCasesOnly = ownCasesOnly;
        this.greedy = greedy;
    }

    /** Any investigation the server knows. For staff commands. */
    public static @NotNull ParserDescriptor<Source, Investigation<?, ?>> investigationParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new InvestigationParser(plugin, false, false), (Class<Investigation<?, ?>>) (Class<?>) Investigation.class);
    }

    /**
     * Only the cases the sender is a detective on, unless they hold the override permission.
     * Suggestions are filtered the same way, so a case they may not see is never offered - a
     * completion list is a disclosure like any other.
     */
    public static @NotNull ParserDescriptor<Source, Investigation<?, ?>> ownInvestigationParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new InvestigationParser(plugin, true, false), (Class<Investigation<?, ?>>) (Class<?>) Investigation.class);
    }

    /**
     * As {@link #ownInvestigationParser}, but consuming the rest of the line.
     * <p>
     * Titles have spaces in them - "Steve Murder" - and a single-token argument would only ever
     * accept the case reference. This keeps the old command's habit of taking a typed title working
     * where the argument is last on the line.
     */
    public static @NotNull ParserDescriptor<Source, Investigation<?, ?>> ownInvestigationTitleParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new InvestigationParser(plugin, true, true), (Class<Investigation<?, ?>>) (Class<?>) Investigation.class);
    }

    @Override
    public @NotNull ArgumentParseResult<Investigation<?, ?>> parse(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        // Quotes are tolerated because a completion offering a title may be pasted back quoted.
        String typed = (greedy ? input.remainingInput() : input.readString()).replace("\"", "").trim();
        if (greedy) {
            input.cursor(input.length());
        }

        Investigation<?, ?> found = resolve(context.sender().source(), typed);
        if (found == null) {
            return ArgumentParseResult.failure(new IllegalArgumentException(
                    "No investigation matches '" + typed + "'."));
        }
        return ArgumentParseResult.success(found);
    }

    private @Nullable Investigation<?, ?> resolve(@NotNull CommandSender sender, @NotNull String typed) {
        List<Investigation<?, ?>> visible = visibleTo(sender);

        try {
            UUID id = UUID.fromString(typed);
            for (Investigation<?, ?> investigation : visible) {
                if (investigation.getUniqueIdentifier().equals(id)) {
                    return investigation;
                }
            }
            return null;
        } catch (IllegalArgumentException notAUuid) {
            // Fall through to reference, then title.
        }

        List<Investigation<?, ?>> byReference = new ArrayList<>();
        for (Investigation<?, ?> investigation : visible) {
            if (CaseReference.matches(investigation.getUniqueIdentifier(), typed)) {
                byReference.add(investigation);
            }
        }
        if (byReference.size() == 1) {
            return byReference.getFirst();
        }
        if (byReference.size() > 1) {
            return null;
        }

        String lowered = typed.toLowerCase();
        List<Investigation<?, ?>> fuzzy = new ArrayList<>();
        for (Investigation<?, ?> investigation : visible) {
            String title = InvestigationTitles.display(investigation.getTitle());
            if (title.equalsIgnoreCase(typed)) {
                return investigation;
            }
            if (title.toLowerCase().contains(lowered)) {
                fuzzy.add(investigation);
            }
        }
        return fuzzy.size() == 1 ? fuzzy.getFirst() : null;
    }

    private @NotNull List<Investigation<?, ?>> visibleTo(@NotNull CommandSender sender) {
        List<Investigation<?, ?>> all;
        try {
            all = new ArrayList<>(plugin.getInvestigationManager().getInvestigations());
        } catch (RuntimeException notReady) {
            // Investigations load after the commands register. Nothing is visible yet rather than
            // an internal error surfacing where a "still starting up" answer belongs.
            return List.of();
        }

        if (!ownCasesOnly || HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(sender)) {
            return all;
        }
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        all.removeIf(investigation -> !investigation.isDetective(player.getUniqueId()));
        return all;
    }

    @Override
    public @NotNull CompletableFuture<? extends Iterable<? extends Suggestion>> suggestionsFuture(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        String partial = input.peekString().toLowerCase();

        List<Suggestion> suggestions = new ArrayList<>();
        for (Investigation<?, ?> investigation : visibleTo(context.sender().source())) {
            // The reference is the token worth offering: it is short, unique and stable, where a
            // title has spaces and changes with the victim's name.
            String reference = CaseReference.of(investigation.getUniqueIdentifier());
            if (reference.toLowerCase().startsWith(partial)) {
                suggestions.add(Suggestion.suggestion(reference));
            }
        }
        return CompletableFuture.completedFuture(suggestions);
    }
}
