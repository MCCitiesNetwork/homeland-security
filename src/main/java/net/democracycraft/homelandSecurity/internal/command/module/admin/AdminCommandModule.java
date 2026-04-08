package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.command.module.CommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parent command module for all admin commands.
 * <p>
 * Usage: /hs admin &lt;submodule&gt; [args...]
 */
public class AdminCommandModule implements CommandModule {

    private static final String PERMISSION = "democracycrime.admin.tools";

    private final HomelandSecurity plugin;
    private final Map<String, SubModule> subModules = new ConcurrentHashMap<>();

    public AdminCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
        loadSubModules();
    }

    private void loadSubModules() {
        registerSubModule(new InvestigationAdminSubModule(plugin));
        registerSubModule(new MinigameAdminSubModule(plugin));
        registerSubModule(new WantedAdminSubModule(plugin));
    }

    private void registerSubModule(@NotNull SubModule subModule) {
        subModules.put(subModule.getName().toLowerCase(), subModule);
    }

    private @Nullable SubModule getSubModule(@NotNull String name) {
        return subModules.get(name.toLowerCase());
    }

    @Override
    public @NotNull String getName() {
        return "admin";
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(PERMISSION);
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission(PERMISSION)) return List.of();

        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return subModules.values().stream()
                    .filter(sub -> sender.hasPermission(sub.getPermission()))
                    .map(SubModule::getName)
                    .filter(name -> name.toLowerCase().startsWith(partial))
                    .toList();
        }

        SubModule subModule = getSubModule(args[0]);
        if (subModule != null && sender.hasPermission(subModule.getPermission())) {
            String[] subArgs = new String[args.length - 1];
            System.arraycopy(args, 1, subArgs, 0, args.length - 1);
            return subModule.getCompletions(sender, subArgs);
        }

        return List.of();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text("You don't have permission to use admin commands.", NamedTextColor.RED));
            return false;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return false;
        }

        SubModule subModule = getSubModule(args[0]);
        if (subModule == null) {
            sender.sendMessage(Component.text("Unknown admin sub-command: " + args[0], NamedTextColor.RED));
            return false;
        }

        if (!sender.hasPermission(subModule.getPermission())) {
            sender.sendMessage(Component.text("You don't have permission for this sub-command.", NamedTextColor.RED));
            return false;
        }

        String[] subArgs = new String[args.length - 1];
        System.arraycopy(args, 1, subArgs, 0, args.length - 1);

        if (subArgs.length < subModule.getMinArgs()) {
            sender.sendMessage(Component.text("Not enough arguments for: " + subModule.getName(), NamedTextColor.RED));
            return false;
        }

        return subModule.execute(sender, subArgs);
    }

    private void sendUsage(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("=== Admin Commands ===", NamedTextColor.GOLD));
        for (SubModule sub : subModules.values()) {
            if (sender.hasPermission(sub.getPermission())) {
                sender.sendMessage(Component.text("  /hs admin " + sub.getName(), NamedTextColor.YELLOW));
            }
        }
    }
}
