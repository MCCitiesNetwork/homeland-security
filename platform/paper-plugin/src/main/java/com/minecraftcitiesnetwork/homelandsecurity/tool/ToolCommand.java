package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ItemTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandSuggestions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import com.minecraftcitiesnetwork.homelandsecurity.util.ItemGives;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs tool <namespace> <key>} - puts an investigation tool item in your own inventory.
 * <p>
 * The two halves of the key stay two arguments rather than one {@code namespace:key}: the second
 * suggestion list is narrowed by the namespace already typed, which a single token cannot do.
 */
public final class ToolCommand {

    private static final @NotNull String NAMESPACE = "namespace";
    private static final @NotNull String KEY = "key";

    private ToolCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull ToolHost plugin) {
        commands.hs().then(Commands.literal("tool")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.CORE_TOOL))
                .then(Commands.argument(NAMESPACE, StringArgumentType.word())
                        .suggests(namespaceSuggestions(plugin))
                        .then(Commands.argument(KEY, StringArgumentType.word())
                                .suggests(keySuggestions(plugin))
                                .executes(context -> execute(plugin, context)))));
        commands.help("/hs tool <namespace> <key>", "Gives yourself an investigation tool item",
                HomelandSecurityPermission.CORE_TOOL).playersOnly();
    }

    private static @NotNull SuggestionProvider<CommandSourceStack> namespaceSuggestions(@NotNull ToolHost plugin) {
        return CommandSuggestions.of((sender, partial) -> {
            return tools(plugin).stream()
                    .map(tool -> tool.keyedDescribable().namespaceKey().getNamespace())
                    .distinct()
                    .filter(namespace -> namespace.toLowerCase(Locale.ROOT).startsWith(partial))
                    .toList();
        });
    }

    /** The key suggestions are narrowed by the namespace already typed, so they read the context. */
    private static @NotNull SuggestionProvider<CommandSourceStack> keySuggestions(@NotNull ToolHost plugin) {
        return (context, builder) -> {
            String partial = builder.getRemainingLowerCase();
            String namespace = CommandArguments.string(context, NAMESPACE);
            tools(plugin).stream()
                    .filter(tool -> tool.keyedDescribable().namespaceKey().getNamespace().equalsIgnoreCase(namespace))
                    .map(tool -> tool.keyedDescribable().namespaceKey().getKey())
                    .filter(key -> key.toLowerCase(Locale.ROOT).startsWith(partial))
                    .forEach(builder::suggest);
            return builder.buildFuture();
        };
    }

    private static int execute(@NotNull ToolHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.TOOL_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        // Giving tools is its own permission on top of the command's main one.
        if (!HomelandSecurityPermission.CORE_TOOL_GIVE.has(player)) {
            Messages.send(player, MessageKeys.TOOL_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }

        String namespace = CommandArguments.string(context, NAMESPACE);
        String key = CommandArguments.string(context, KEY);

        NamespacedKey toolKey;
        try {
            toolKey = new NamespacedKey(namespace, key);
        } catch (IllegalArgumentException malformed) {
            // A key Bukkit will not even build cannot name a registered tool, so it answers the
            // same way an unregistered one does rather than surfacing the constructor's throw.
            Messages.send(player, MessageKeys.TOOL_NOT_FOUND, Messages.value("tool", namespace + ":" + key));
            return Command.SINGLE_SUCCESS;
        }

        Optional<Tool<?>> found = plugin.toolRegistry().getToolByNamespacedKey(toolKey);
        if (found.isEmpty()) {
            Messages.send(player, MessageKeys.TOOL_NOT_FOUND, Messages.value("tool", String.valueOf(toolKey)));
            return Command.SINGLE_SUCCESS;
        }
        Tool<?> tool = found.orElseThrow();

        if (tool instanceof ItemTool<?> itemTool) {
            ItemGives.giveOrDrop(player, itemTool.itemStack());
            return Command.SINGLE_SUCCESS;
        }

        Messages.send(player, MessageKeys.TOOL_NOT_AN_ITEM, Messages.value("tool", String.valueOf(toolKey)));
        return Command.SINGLE_SUCCESS;
    }

    /** Empty while the registry is still filling, which reads as "nothing to complete". */
    private static @NotNull List<? extends Tool<?>> tools(@NotNull ToolHost plugin) {
        try {
            ToolRegistry registry = plugin.toolRegistry();
            return List.copyOf(registry.allTools());
        } catch (RuntimeException notReady) {
            return List.of();
        }
    }
}
