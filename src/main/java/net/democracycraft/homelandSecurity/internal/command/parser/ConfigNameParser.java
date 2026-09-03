package net.democracycraft.homelandSecurity.internal.command.parser;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.context.CommandInput;
import org.incendo.cloud.parser.ArgumentParseResult;
import org.incendo.cloud.parser.ArgumentParser;
import org.incendo.cloud.parser.ParserDescriptor;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A registered config, by the name {@code /hs admin config} inspects it under.
 * <p>
 * Rejecting an unknown name here rather than in the handler is the point: the command cannot run
 * with a config that does not exist, and the same list drives both the suggestion and the check.
 */
public final class ConfigNameParser implements ArgumentParser<Source, String>, SuggestionProvider<Source> {

    private final @NotNull HomelandSecurity plugin;

    private ConfigNameParser(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    public static @NotNull ParserDescriptor<Source, String> configNameParser(@NotNull HomelandSecurity plugin) {
        return ParserDescriptor.of(new ConfigNameParser(plugin), String.class);
    }

    @Override
    public @NotNull ArgumentParseResult<String> parse(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        String typed = input.readString();

        for (String name : names()) {
            if (name.equalsIgnoreCase(typed)) {
                return ArgumentParseResult.success(name);
            }
        }
        return ArgumentParseResult.failure(new IllegalArgumentException(
                "Unknown config '" + typed + "'. Tab completion lists them."));
    }

    @Override
    public @NotNull CompletableFuture<? extends Iterable<? extends Suggestion>> suggestionsFuture(
            @NotNull CommandContext<Source> context,
            @NotNull CommandInput input) {
        String partial = input.peekString().toLowerCase();

        List<Suggestion> suggestions = new ArrayList<>();
        for (String name : names()) {
            if (name.toLowerCase().startsWith(partial)) {
                suggestions.add(Suggestion.suggestion(name));
            }
        }
        return CompletableFuture.completedFuture(suggestions);
    }

    /** Empty while configs are still registering, which reads as "nothing to complete". */
    private @NotNull List<String> names() {
        try {
            return plugin.getConfigManager().getConfigNames();
        } catch (RuntimeException notReady) {
            return List.of();
        }
    }
}
