package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.command.module.CommandModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public abstract class ParentCommand implements CommandExecutor, TabCompleter {

    protected final Map<String, CommandModule> modules = new ConcurrentHashMap<>();

    protected final HomelandSecurity plugin;

    protected ParentCommand(HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    protected boolean executeModules(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        String commandModuleName = args.length > 0 ? args[0] : null;
        if(commandModuleName == null) return false;

        CommandModule module = getModule(commandModuleName);
        if(module != null){
            if(args.length < module.getMinArgs()){
                sender.sendMessage(Component.text("Not enough arguments for command module " + module.getName() + "!", NamedTextColor.RED));
                return false;
            }
            String [] commandArgs = new String[args.length - 1];
            System.arraycopy(args, 1, commandArgs, 0, args.length - 1);

            return module.execute(sender, commandArgs);
        }

        return false;
    }

    protected @Nullable CommandModule getModule(@NotNull String name){
        return modules.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    protected @NotNull List<String> resolveCompletions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length == 0) {
            return List.of();
        }

        // First argument: suggest module names
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return modules.values()
                    .stream()
                    .map(CommandModule::getName)
                    .filter(name -> name.toLowerCase().startsWith(partial))
                    .toList();
        }

        // Subsequent arguments: delegate to the module
        String moduleName = args[0];
        CommandModule module = getModule(moduleName);

        if (module != null) {
            // Pass arguments without the module name
            String[] moduleArgs = new String[args.length - 1];
            System.arraycopy(args, 1, moduleArgs, 0, args.length - 1);
            return module.getCompletions(sender, moduleArgs);
        }

        return List.of();
    }

    public void putModule(@NotNull CommandModule module){
        if(modules.containsKey(module.getName()))
            throw new IllegalArgumentException("Command module with name " + module.getName() + " already exists!");
        modules.put(module.getName(), module);
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String @NotNull [] args) {
        return executeModules(sender, args);
    }


    @Override
    public @Nullable List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String @NotNull [] args) {
        return resolveCompletions(sender, args);
    }

    public abstract @NotNull String getName();
}
