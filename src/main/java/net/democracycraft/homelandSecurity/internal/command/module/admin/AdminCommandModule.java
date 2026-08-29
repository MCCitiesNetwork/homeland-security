package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.HelpRenderer;
import net.democracycraft.homelandSecurity.internal.command.module.CommandModule;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.democracycraft.homelandSecurity.internal.data.config.game.HelpConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Parent command module for all admin commands.
 * <p>
 * Usage: /hs admin &lt;submodule&gt; [args...]
 */
public class AdminCommandModule implements CommandModule {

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
        registerSubModule(new ScannerAdminCommandModule(plugin));
        registerSubModule(new ConfigAdminSubModule(plugin));
        registerSubModule(new JailAdminSubModule(plugin));
        registerSubModule(new ReleaseAdminSubModule(plugin));
        registerSubModule(new SentenceAdminSubModule(plugin));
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
        return List.of(HomelandSecurityPermission.ADMIN_TOOLS.getPermission());
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!HomelandSecurityPermission.ADMIN_TOOLS.has(sender)) return List.of();

        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return Stream.concat(
                            Stream.of("help"),
                            subModules.values().stream()
                                    .filter(sub -> sender.hasPermission(sub.getPermission()))
                                    .map(SubModule::getName))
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
        if (!HomelandSecurityPermission.ADMIN_TOOLS.has(sender)) {
            sender.sendMessage(Component.text("You don't have permission to use admin commands.", NamedTextColor.RED));
            return false;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendUsage(sender);
            return args.length > 0;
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

    /**
     * The admin help: permission-filtered like the plain help, rendered through the same
     * {@link HelpRenderer} templates.
     */
    private void sendUsage(@NotNull CommandSender sender) {
        List<HelpRenderer.HelpEntry> entries = subModules.values().stream()
                .filter(sub -> sender.hasPermission(sub.getPermission()))
                .sorted(Comparator.comparing(SubModule::getName))
                .map(sub -> new HelpRenderer.HelpEntry(
                        "/hs admin " + sub.getName(),
                        sub.getDescribable(),
                        sub.getPermission()
                ))
                .toList();

        HelpConfig helpConfig;
        try {
            helpConfig = plugin.getHelpConfig();
        } catch (IllegalStateException notLoadedYet) {
            helpConfig = null;
        }

        HelpRenderer.render(sender, helpConfig, "/hs admin", entries);
    }
}
