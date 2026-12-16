package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Collection;
import java.util.Locale;
import java.util.function.BiFunction;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/** Suggestions for an argument, from what has been typed of it so far. */
public final class CommandSuggestions {

    private CommandSuggestions() {
    }

    /**
     * @param candidates given the sender and what they have typed of this argument, in lower case,
     *                   returns the values to offer; it does the matching. The server asks for
     *                   suggestions before the plugin has finished starting, so a candidate list read
     *                   from something built late checks that it is ready and offers nothing until it is.
     */
    public static @NotNull SuggestionProvider<CommandSourceStack> of(
            @NotNull BiFunction<CommandSender, String, Collection<String>> candidates) {
        return (context, builder) -> {
            candidates.apply(context.getSource().getSender(), builder.getRemainingLowerCase()).forEach(builder::suggest);
            return builder.buildFuture();
        };
    }

    /** Fixed words, offered when they start with what has been typed. */
    public static @NotNull SuggestionProvider<CommandSourceStack> words(@NotNull Collection<String> words) {
        return of((sender, typed) -> words.stream().filter(word -> word.toLowerCase(Locale.ROOT).startsWith(typed)).toList());
    }
}
