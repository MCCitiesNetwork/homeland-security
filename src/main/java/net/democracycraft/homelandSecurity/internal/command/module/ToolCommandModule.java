package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.stream.Stream;

public class ToolCommandModule implements CommandModule{

    private final ToolRegistry toolRegistry;

    public ToolCommandModule(@NonNull HomelandSecurity plugin) {
        this.toolRegistry = plugin.getToolRegistry();
    }

    @Override
    public @NotNull String getName() {
        return "tool";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Gives yourself an investigation tool item");
    }

    @Override
    public int getMinArgs() {
        return 2;
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NonNull @NotNull String @NonNull [] args) {

        int argLength = args.length;

        Stream<? extends Tool<?>> tools = toolRegistry.getAllTools().stream();

        return switch (argLength) {
            case 1 -> tools
                    .map(tool -> tool.getKeyedDescribable().getNamespaceKey().getNamespace())
                    .distinct()
                    .filter(ns -> ns.toLowerCase().startsWith(args[0].toLowerCase()))
                    .toList();
            case 2 -> {
                String namespace = args[0];
                yield toolRegistry.getAllTools().stream()
                        .filter(tool -> tool.getKeyedDescribable().getNamespaceKey().getNamespace().equalsIgnoreCase(namespace))
                        .map(tool -> tool.getKeyedDescribable().getNamespaceKey().getKey())
                        .filter(key -> key.toLowerCase().startsWith(args[1].toLowerCase()))
                        .toList();
            }
            default -> List.of();
        };

    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NonNull @NotNull String @NonNull [] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be executed by a player!");
            return false;
        }

        // Giving tools is its own permission on top of the module's main one.
        if (!HomelandSecurityPermission.CORE_TOOL_GIVE.has(player)) {
            sender.sendMessage("You don't have permission to give yourself tools.");
            return false;
        }

        if (args.length < 2) {
            sender.sendMessage("Usage: /homelandsecurity tool <namespace> <key>");
            return false;
        }

        String namespace = args[0];
        String key = args[1];

        NamespacedKey toolKey = new NamespacedKey(namespace, key);

        Tool<?> tool = toolRegistry.getToolByNamespacedKey(toolKey);

        if (tool == null) {
            sender.sendMessage("Tool not found: " + toolKey);
            return false;
        }

        if (tool instanceof ItemTool<?> itemTool) {
            player.getInventory().addItem(itemTool.getItemStack());
            return true;
        }

        sender.sendMessage("Tool is not an item tool: " + toolKey);
        return false;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of("homelandsecurity.tool");
    }
}
