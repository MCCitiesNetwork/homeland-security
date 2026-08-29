package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.command.HelpRenderer;
import net.democracycraft.homelandSecurity.internal.command.ParentCommand;
import net.democracycraft.homelandSecurity.internal.data.config.game.HelpConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * The help screen: every parent-command module the sender is allowed to use, one configured line
 * each. Commands the sender lacks permission for simply do not appear - the help shows what you
 * can do, not what exists.
 */
public class HelpCommandModule implements CommandModule {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull ParentCommand parentCommand;

    public HelpCommandModule(@NotNull HomelandSecurity plugin, @NotNull ParentCommand parentCommand) {
        this.plugin = plugin;
        this.parentCommand = parentCommand;
    }

    @Override
    public @NotNull String getName() {
        return "help";
    }

    @Override
    public int getMinArgs() {
        return 0;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of();
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Shows every command you are allowed to use");
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        return List.of();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        List<HelpRenderer.HelpEntry> entries = parentCommand.getModules().stream()
                .filter(module -> parentCommand.hasAnyModulePermission(sender, module))
                .sorted(Comparator.comparing(CommandModule::getName))
                .map(module -> new HelpRenderer.HelpEntry(
                        parentCommand.getDisplayLabel() + " " + module.getName(),
                        module.getDescribable(),
                        permissionDisplay(module.getPermissions())
                ))
                .toList();

        HelpRenderer.render(sender, helpConfig(), parentCommand.getDisplayLabel(), entries);
        return true;
    }

    private static @NotNull String permissionDisplay(@NotNull List<String> permissions) {
        return permissions.isEmpty() ? "none" : String.join(", ", permissions);
    }

    private @Nullable HelpConfig helpConfig() {
        try {
            return plugin.getHelpConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
