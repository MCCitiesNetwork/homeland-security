package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.command.module.CommandModule;
import net.democracycraft.homelandSecurity.internal.data.config.game.HelpConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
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
        if (args.length == 0) {
            sendAvailableModules(sender);
            return false;
        }

        CommandModule module = getModule(args[0]);
        if (module == null) {
            sendAvailableModules(sender);
            return false;
        }

        // Central gate: the sender must hold at least one of the module's main permissions.
        // Modules keep their finer-grained internal checks (self vs other, per-subcommand).
        if (!hasAnyModulePermission(sender, module)) {
            sender.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return false;
        }

        String[] commandArgs = new String[args.length - 1];
        System.arraycopy(args, 1, commandArgs, 0, args.length - 1);

        // Minimum arguments are counted excluding the module name, matching what execute receives.
        if (commandArgs.length < module.getMinArgs()) {
            sender.sendMessage(Component.text("Not enough arguments for /" + getName() + " " + module.getName() + ".", NamedTextColor.RED));
            return false;
        }

        return module.execute(sender, commandArgs);
    }

    /**
     * Runs one of this command's subcommands as if it had been typed out in full.
     * <p>
     * This is what shortcut commands ({@code /911}, {@code /cases}) are built on: they resolve to a
     * subcommand that already exists and route through here, so they inherit its permission gate,
     * its argument checks and its handler. A shortcut must never reimplement what it points at -
     * two copies of the same command drift, and the shortcut is the copy nobody remembers to update.
     *
     * @param sender who is running the command
     * @param args   the subcommand and its arguments, e.g. {@code "emergency", "menu"}
     * @return whether the subcommand ran
     */
    public boolean dispatch(@NotNull CommandSender sender, @NotNull String @NotNull ... args) {
        // Modules load late (after configs and the database), so a shortcut used during startup
        // would otherwise answer with this parent's usage line, which names a command the player
        // did not type.
        if (args.length > 0 && getModule(args[0]) == null) {
            sender.sendMessage(Component.text("That command is still loading. Please try again in a moment.", NamedTextColor.YELLOW));
            return false;
        }

        return executeModules(sender, args);
    }

    /**
     * Completes a subcommand as if it had been typed out in full, so a shortcut command suggests
     * exactly what the long form does.
     *
     * @param sender who is completing
     * @param args   the subcommand and the arguments typed so far
     * @return the suggestions
     */
    public @NotNull List<String> complete(@NotNull CommandSender sender, @NotNull String @NotNull ... args) {
        return resolveCompletions(sender, args);
    }

    /**
     * Whether the sender holds at least one of the module's main permissions. A module declaring
     * no permissions is open to everyone.
     */
    public boolean hasAnyModulePermission(@NotNull CommandSender sender, @NotNull CommandModule module) {
        List<String> permissions = module.getPermissions();
        if (permissions.isEmpty()) {
            return true;
        }
        return permissions.stream().anyMatch(sender::hasPermission);
    }

    /**
     * The label help screens print for this command, e.g. {@code /hs}. Defaults to the command
     * name; commands with a well-known short alias override it.
     */
    public @NotNull String getDisplayLabel() {
        return "/" + getName();
    }

    /**
     * The registered modules, for surfaces that enumerate commands (help).
     */
    public @NotNull Collection<CommandModule> getModules() {
        return modules.values();
    }

    /**
     * Running the bare parent renders the same permission-filtered help screen the help module
     * shows, so both entrances read identically.
     */
    private void sendAvailableModules(@NotNull CommandSender sender) {
        List<HelpRenderer.HelpEntry> entries = modules.values().stream()
                .filter(module -> hasAnyModulePermission(sender, module))
                .sorted(Comparator.comparing(CommandModule::getName))
                .map(module -> new HelpRenderer.HelpEntry(
                        getDisplayLabel() + " " + module.getName(),
                        module.getDescribable(),
                        module.getPermissions().isEmpty() ? "none" : String.join(", ", module.getPermissions())
                ))
                .toList();

        HelpConfig helpConfig;
        try {
            helpConfig = plugin.getHelpConfig();
        } catch (IllegalStateException notLoadedYet) {
            helpConfig = null;
        }

        HelpRenderer.render(sender, helpConfig, getDisplayLabel(), entries);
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

        // First argument: suggest only the modules the sender may actually use.
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return modules.values()
                    .stream()
                    .filter(module -> hasAnyModulePermission(sender, module))
                    .map(CommandModule::getName)
                    .filter(name -> name.toLowerCase().startsWith(partial))
                    .toList();
        }

        // Subsequent arguments: delegate to the module, gated by the same permissions.
        String moduleName = args[0];
        CommandModule module = getModule(moduleName);

        if (module != null && hasAnyModulePermission(sender, module)) {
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
