package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs tool <namespace> <key>} - puts an investigation tool item in your own inventory.
 * <p>
 * The two halves of the key stay two arguments rather than one {@code namespace:key}: the second
 * suggestion list is narrowed by the namespace already typed, which a single token cannot do.
 */
public record ToolCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    private static final String NAMESPACE = "namespace";
    private static final String KEY = "key";

    public ToolCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("tool")
                .commandDescription(Description.of("Gives yourself an investigation tool item"))
                .permission(HomelandSecurityPermission.CORE_TOOL.getPermission())
                .required(NAMESPACE, StringParser.stringParser(), namespaceSuggestions())
                .required(KEY, StringParser.stringParser(), keySuggestions())
                .handler(this::execute)
                .build();
    }

    private @NotNull SuggestionProvider<Source> namespaceSuggestions() {
        return SuggestionProvider.blockingStrings((_, input) -> {
            String partial = input.peekString().toLowerCase(Locale.ROOT);
            return tools().stream()
                    .map(tool -> tool.getKeyedDescribable().getNamespaceKey().getNamespace())
                    .distinct()
                    .filter(namespace -> namespace.toLowerCase(Locale.ROOT).startsWith(partial))
                    .toList();
        });
    }

    private @NotNull SuggestionProvider<Source> keySuggestions() {
        return SuggestionProvider.blockingStrings((context, input) -> {
            String partial = input.peekString().toLowerCase(Locale.ROOT);
            String namespace = context.getOrDefault(NAMESPACE, "");
            return tools().stream()
                    .filter(tool -> tool.getKeyedDescribable().getNamespaceKey().getNamespace().equalsIgnoreCase(namespace))
                    .map(tool -> tool.getKeyedDescribable().getNamespaceKey().getKey())
                    .filter(key -> key.toLowerCase(Locale.ROOT).startsWith(partial))
                    .toList();
        });
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.TOOL_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();

        // Giving tools is its own permission on top of the command's main one.
        if (!HomelandSecurityPermission.CORE_TOOL_GIVE.has(player)) {
            Messages.send(player, MessageKeys.TOOL_NO_PERMISSION);
            return;
        }

        String namespace = context.get(NAMESPACE);
        String key = context.get(KEY);

        NamespacedKey toolKey;
        try {
            toolKey = new NamespacedKey(namespace, key);
        } catch (IllegalArgumentException malformed) {
            // A key Bukkit will not even build cannot name a registered tool, so it answers the
            // same way an unregistered one does rather than surfacing the constructor's throw.
            Messages.send(player, MessageKeys.TOOL_NOT_FOUND, Messages.value("tool", namespace + ":" + key));
            return;
        }

        Tool<?> tool = plugin.getToolRegistry().getToolByNamespacedKey(toolKey);
        if (tool == null) {
            Messages.send(player, MessageKeys.TOOL_NOT_FOUND, Messages.value("tool", String.valueOf(toolKey)));
            return;
        }

        if (tool instanceof ItemTool<?> itemTool) {
            player.getInventory().addItem(itemTool.getItemStack());
            return;
        }

        Messages.send(player, MessageKeys.TOOL_NOT_AN_ITEM, Messages.value("tool", String.valueOf(toolKey)));
    }

    /** Empty while the registry is still filling, which reads as "nothing to complete". */
    private @NotNull List<? extends Tool<?>> tools() {
        try {
            ToolRegistry registry = plugin.getToolRegistry();
            return List.copyOf(registry.getAllTools());
        } catch (RuntimeException notReady) {
            return List.of();
        }
    }
}
